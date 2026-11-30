-- =============================================================================
-- Prestape API · Usuarios y privilegios de base de datos (mínimo privilegio)
-- -----------------------------------------------------------------------------
-- Ejecutar como superusuario DESPUÉS de crear el esquema. Reemplazar las
-- contraseñas por valores generados (p. ej. `openssl rand -base64 24`) y
-- guardarlas en el gestor de secretos, nunca en el repositorio.
--
--   prestape_owner     Dueño del esquema. Lo usa Flyway (DDL) al desplegar.
--   prestape_app       La API en ejecución: sólo lectura/escritura de datos (DML),
--                      sin poder crear, alterar ni borrar tablas.
--   prestape_readonly  Reportes, auditoría y respaldos (sólo SELECT).
--
-- Las contraseñas de los usuarios de la aplicación NO se guardan aquí: la API
-- las almacena cifradas con BCrypt en users.password.
-- =============================================================================

-- 1. Roles de conexión
CREATE ROLE prestape_owner    LOGIN PASSWORD 'CAMBIAR_owner';
CREATE ROLE prestape_app      LOGIN PASSWORD 'CAMBIAR_app' CONNECTION LIMIT 20;
CREATE ROLE prestape_readonly LOGIN PASSWORD 'CAMBIAR_readonly' CONNECTION LIMIT 5;

-- 2. Nadie más puede conectarse ni crear objetos en el esquema público
DO $$
BEGIN
    EXECUTE format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database());
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO prestape_owner, prestape_app, prestape_readonly',
                   current_database());
END $$;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;

-- 3. El dueño del esquema y de sus objetos es prestape_owner
ALTER SCHEMA public OWNER TO prestape_owner;
DO $$
DECLARE obj record;
BEGIN
    FOR obj IN SELECT tablename FROM pg_tables WHERE schemaname = 'public' LOOP
        EXECUTE format('ALTER TABLE public.%I OWNER TO prestape_owner', obj.tablename);
    END LOOP;
    FOR obj IN SELECT sequence_name FROM information_schema.sequences WHERE sequence_schema = 'public' LOOP
        EXECUTE format('ALTER SEQUENCE public.%I OWNER TO prestape_owner', obj.sequence_name);
    END LOOP;
END $$;

-- 4. Aplicación: sólo DML sobre las tablas existentes y las que cree Flyway después
GRANT USAGE ON SCHEMA public TO prestape_app, prestape_readonly;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO prestape_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO prestape_app;
REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM prestape_app;
ALTER DEFAULT PRIVILEGES FOR ROLE prestape_owner IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO prestape_app;
ALTER DEFAULT PRIVILEGES FOR ROLE prestape_owner IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO prestape_app;

-- 5. Sólo lectura
GRANT SELECT ON ALL TABLES IN SCHEMA public TO prestape_readonly;
ALTER DEFAULT PRIVILEGES FOR ROLE prestape_owner IN SCHEMA public
    GRANT SELECT ON TABLES TO prestape_readonly;

-- 6. Configuración de la API con esta separación (variables de entorno):
--    DB_USER=prestape_app                        (conexión de la aplicación)
--    SPRING_FLYWAY_USER=prestape_owner           (migraciones)
--    SPRING_FLYWAY_PASSWORD=<contraseña de prestape_owner>

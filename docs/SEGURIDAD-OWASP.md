# Revisión de seguridad — OWASP Top 10 (prestape-api)

Ya existían: BCrypt, JWT firmado con HMAC, bloqueo tras 5 intentos fallidos por email,
`@PreAuthorize` por rol, filtrado de préstamos por solicitante (sin IDOR), escape de `LIKE`,
JPA Criteria (sin SQL concatenado), errores genéricos y actuator restringido.

## Cambios aplicados

| OWASP | Hallazgo | Cambio |
|---|---|---|
| A01 Control de acceso | Un SUPERVISOR podía editar el correo y los datos de un ADMIN | `UserService.update` rechaza con 403 si el objetivo es ADMIN y quien edita no lo es |
| A02 / A05 | HSTS y versión de nginx expuesta | nginx: `ssl_protocols TLSv1.2 TLSv1.3`, `server_tokens off`, HSTS |
| A04 / A07 Fuerza bruta | Bloqueo sólo por email: sin límite por IP para probar muchos correos ni para registros masivos | `AuthRateLimitFilter`: 20 peticiones/min por IP en `/api/auth/**` → 429 + `Retry-After`. `server.forward-headers-strategy=native` para tomar la IP real detrás de nginx |
| A04 Disponibilidad | El mapa de intentos fallidos crecía sin límite (los fallos sin bloqueo nunca se borraban) | Los fallos caducan a los 15 min y se purgan cada 15 min |
| A05 Configuración | Sin CSP, Referrer-Policy ni Permissions-Policy | CSP `default-src 'none'; frame-ancestors 'none'`, `no-referrer`, `Permissions-Policy`, HSTS, `X-Frame-Options: DENY` |
| A05 Configuración | Páginas de error de Spring podían incluir mensajes internos | `server.error.include-*=never`, whitelabel desactivado |
| A05 Repositorio | Carpeta `.metadata/` de Eclipse versionada (logs y rutas locales) | Quitada del índice y añadida a `.gitignore`; `.env.example` sin secretos |
| A07 Autenticación | Creación de usuarios aceptaba contraseñas de 6 caracteres; sin complejidad | Registro y creación: 8–72 caracteres con mayúscula, minúscula y número. Login con tamaño máximo |
| A07 / A08 JWT | Token sin emisor | Claim `iss=prestape-api` obligatorio al validar, tolerancia de reloj de 30 s |
| A09 Registro | Tokens inválidos se descartaban sin rastro | Log `debug` del rechazo (sin el token) |
| Migraciones | Flyway sólo creaba `ADMIN`, `ANALYST` y `CLIENT`; el código usa `STUDENT`, `TEACHER` y `SUPERVISOR`, así que en una base nueva nadie podía registrarse | `V18__seed_application_roles.sql`: crea esos roles y el límite de préstamos por defecto sólo si no existen (en Supabase no cambia nada) |

Pruebas nuevas: `AuthRateLimitFilterTest`, `SecurityHeadersTest`, `UserServiceSecurityTest`,
`ManagementRoutesSecurityTest`, `GlobalExceptionHandlerTest`, casos de IDOR en `LoanServiceTest` y uno más en
`LoginAttemptServiceTest`. `mvn clean test`: 65 pruebas (incluye las `@Nested`), 0 fallos.

**Efecto del cambio de emisor:** los tokens emitidos antes del despliegue dejan de ser válidos;
los usuarios tendrán que iniciar sesión de nuevo una vez.

## Pendiente / recomendado

- **A06**: ejecutar `mvn dependency-check:check` (plugin ya configurado; requiere `NVD_API_KEY`) y añadirlo al job `qa` de CI.
- **A07**: invalidar tokens al cambiar contraseña (requiere columna `password_changed_at`) y reducir `JWT_EXPIRATION_MS` (hoy 8 h).
- **A07**: `/api/auth/register` responde 409 si el correo existe (permite enumerar correos). Aceptable con el límite por IP; para eliminarlo haría falta verificación por correo.
- **Build**: ejecutar siempre `mvn clean` antes de empaquetar; quedó en `target/` un `DashboardController` ya borrado del código que seguía publicándose como `/api/dashboard/admin`.
- **A02**: `JWT_SECRET` de al menos 32 bytes aleatorios (`openssl rand -base64 48`), distinto por entorno.
- Si hay varias instancias detrás del balanceador, mover los límites (`LoginAttemptService`, `AuthRateLimitFilter`) a Redis u otro almacén compartido.

## Escaneo dinámico con OWASP ZAP (29/11/2026)

### Primera pasada (limitada)

Alcance acotado: sólo rutas GET con un usuario estudiante, sin cuerpos JSON. Sirve para lo que
encontró, pero **no** demuestra ausencia de inyección en escrituras ni de IDOR.

ZAP 2.17.1 en modo automatizado contra `http://localhost:8080` (API y `/actuator`), autenticado como
estudiante, con escaneo activo de 12 min. Se excluyó `/api/auth/**` (crearía usuarios y el límite por IP
respondería 429). Informe: [`docs/zap/zap-report.html`](zap/zap-report.html). ~3.300 peticiones.

| Riesgo | Hallazgo | Estado |
|---|---|---|
| Bajo | *Timestamp Disclosure* en `/api/me` | Falso positivo: el número era parte del correo del usuario de prueba |
| Medio (revisando el log de la API, ZAP no lo marcó) | 17 respuestas **500** al enviar `Content-Type: application/x-www-form-urlencoded` a `POST /api/users`, `/api/equipments`, `/api/loans`, `/api/kits` | Corregido: las excepciones 4xx de Spring MVC responden con su estado (415, 406, 400) |
| Medio (A01, revisión manual de las respuestas) | Un estudiante que llamaba a rutas de gestión (`POST /api/users`, `PUT /api/equipments/{id}`…) recibía **400 con todos los campos y reglas de validación** en vez de 403, porque `@PreAuthorize` se evalúa después de validar el cuerpo | Corregido: reglas por URL y método en `SecurityConfig` (403 antes de leer el cuerpo); `@PreAuthorize` queda como segunda capa |

### Segunda pasada: OpenAPI por rol + control de acceso

Base de datos aislada `prestape_zap` en Postgres local (Flyway desde cero), nunca la de Supabase.
Usuarios: admin, supervisor y dos estudiantes, con un préstamo cada estudiante.

**ZAP con la especificación OpenAPI** (`/v3/api-docs`, 42 operaciones incluidos POST/PUT/DELETE con cuerpos
JSON), un escaneo activo como admin y otro como estudiante: ~38.000 peticiones.
Informes: [`zap-openapi-admin.html`](zap/zap-openapi-admin.html),
[`zap-openapi-alumnob.html`](zap/zap-openapi-alumnob.html) y, tras las correcciones,
[`zap-openapi-admin-v2.html`](zap/zap-openapi-admin-v2.html).

| Riesgo | Hallazgo | Estado |
|---|---|---|
| Alto según ZAP (confianza media) | *SQL Injection* en `search` y campos de `POST /api/users` | **Falso positivo** verificado a mano: `x'\|\|pg_sleep(5)\|\|'` responde en 0,02 s; `' OR '1'='1` devuelve 0 resultados (se busca literal); `%` y `_` están escapados. Las diferencias que vio ZAP son mensajes de validación distintos. No hay SQL nativo con concatenación |
| Medio (log de la API) | 45 respuestas **500** con query strings mal formadas (`?=x`) en cualquier GET | Corregido: `InvalidParameterException` → 400. Repetido el escaneo: **0 respuestas 500** |
| Bajo | *Application Error Disclosure* en `/api/dashboard/admin` | Clase obsoleta en `target/` (controlador borrado en `25f0677`). Desaparece con `mvn clean` → 404 |

**Verificación de control de acceso** ([`security/access_control_check.py`](../security/access_control_check.py)):
43/43 correctas.

- IDOR horizontal: el estudiante B no ve, no busca, no cancela ni crea préstamos de A; un préstamo
  ajeno y uno inexistente responden igual (no se puede enumerar).
- Escalamiento vertical: 23 rutas de gestión responden 403 a un estudiante sin exponer validaciones.
- Supervisor no puede editar ni suspender a un admin ni leer la especificación OpenAPI; el admin sí (control positivo).
- Tokens `alg=none` o alterados → 401; registro con `type=ADMIN` o campos extra (`role`, `roles`) no da privilegios.

Sigue fuera de alcance: `/api/auth/**` en el escaneo activo (el límite por IP responde 429) y la
infraestructura de producción (nginx/TLS).

### Repetir las pruebas

**Nunca contra Supabase ni producción**: el escaneo como admin crea, modifica y borra datos.

1. Crear una base vacía en Postgres local (`CREATE DATABASE prestape_zap`).
2. `mvn clean` y levantar la API apuntando a ella con OpenAPI activo:
   `API_DOCS_ENABLED=true mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Dspring.datasource.url=jdbc:postgresql://localhost:5432/prestape_zap -Dspring.datasource.username=... -Dspring.datasource.password=..."`
3. Registrar cuatro usuarios (los roles ya los crea `V18`),
   asignar ADMIN y SUPERVISOR en `user_roles` y crear un préstamo por estudiante.
4. `python security/access_control_check.py` con las variables de entorno descritas en el script.
5. Descargar la especificación con un token de admin (`GET /v3/api-docs`) y ejecutar ZAP en otro puerto
   (por defecto usa el 8080): `java -jar zap-2.17.1.jar -cmd -port 8091 -autorun plan.yaml`, con los jobs
   `replacer` (cabecera `Authorization`), `openapi`, `activeScan` y `report`; una vez por rol.
6. Revisar el log de la API por respuestas 5xx: ZAP no siempre las reporta como alerta.

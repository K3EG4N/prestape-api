# Prestape API

API REST para la gestión de préstamos de equipos de laboratorio. Administra usuarios, el catálogo
de equipos, categorías y kits, y el ciclo completo de cada préstamo: reserva, entrega, devolución y
cancelación. La consume el cliente web [PrestaPe](https://github.com/K3EG4N/prestape), hecho en React.

**Problema que resuelve:** el préstamo de equipos de laboratorio se controla de forma manual, sin
visibilidad de qué equipos están disponibles, quién los tiene ni cuándo deben volver. Prestape
centraliza las reservas, controla la disponibilidad y las reglas de préstamo y deja trazabilidad de
cada entrega y devolución.

| Enlace | URL |
|---|---|
| Repositorio de la API | https://github.com/K3EG4N/prestape-api |
| Repositorio del cliente web | https://github.com/K3EG4N/prestape |
| API desplegada | https://prestape-api-fmaybdhtc9e3ajdb.brazilsouth-01.azurewebsites.net/actuator/health |
| Video de la exposición | _POR COMPLETAR_ |

### Integrantes

| Integrante | Código | Rol |
|---|---|---|
| Juan Felipe Espinoza Huarcaya | U24315349 | _POR COMPLETAR_ |

## Contenido

- [Funcionalidades](#funcionalidades)
- [Tecnologías](#tecnologías)
- [Arquitectura](#arquitectura)
- [Modelo de dominio](#modelo-de-dominio)
- [Roles y permisos](#roles-y-permisos)
- [Endpoints](#endpoints)
- [Seguridad](#seguridad)
- [Puesta en marcha](#puesta-en-marcha)
- [Configuración](#configuración)
- [Pruebas](#pruebas)
- [Documentación](#documentación)
- [Integración y despliegue continuo](#integración-y-despliegue-continuo)
- [Observabilidad](#observabilidad)

## Funcionalidades

- **Préstamos**: reserva de equipos sueltos o kits, con validación de horario de atención, anticipación
  mínima, duración máxima y límites por rol. Registro de entrega y devolución con la condición de cada
  equipo, detección de devoluciones tardías y cancelación automática de reservas no recogidas.
- **Inventario**: equipos con código autogenerado, número de serie único, condición y disponibilidad;
  categorías y kits.
- **Usuarios**: registro de estudiantes y docentes, perfil personal obligatorio, administración de
  cuentas, suspensión y reactivación.
- **Configuración**: horario semanal, reglas de préstamo y límites por rol editables sin desplegar.
- **Reportes**: exportación a Excel (XLSX) de usuarios, equipos, categorías, kits y préstamos.

## Tecnologías

| Componente | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation, Actuator) |
| Base de datos | PostgreSQL (Supabase en la nube) |
| Migraciones | Flyway |
| Autenticación | JWT (JJWT 0.12) con Spring Security |
| Especificación de la API | springdoc-openapi 3 (OpenAPI 3.1, desactivada en producción) |
| Reportes | Apache POI (XLSX) |
| Métricas | Micrometer + Prometheus |
| Logging | SLF4J + Logback |
| Pruebas | JUnit 5, Mockito, Spring Security Test, JaCoCo |
| Build | Maven |
| CI/CD | GitHub Actions → Azure App Service |

## Arquitectura

Arquitectura en capas sobre el patrón MVC de Spring. Cada capa depende sólo de la inmediatamente inferior.

```mermaid
flowchart LR
    Cliente["Cliente web (React)"] -->|HTTPS + JWT| Filtros
    subgraph API["prestape-api"]
        Filtros["Filtros de seguridad"] --> Controller
        Controller --> Service
        Service --> Repository
        Service --> Report["Reportes XLSX"]
        Scheduler["Tarea programada"] --> Service
    end
    Repository -->|JPA / Flyway| DB[(PostgreSQL)]
```

| Capa | Paquete | Responsabilidad |
|---|---|---|
| Controller | `controller` | Recibe las peticiones HTTP, valida la entrada y aplica la autorización por rol. |
| Service | `service` | Reglas de negocio y límites transaccionales. |
| Repository | `repository`, `specifications` | Acceso a datos con Spring Data JPA y filtros dinámicos con Specifications. |
| Seguridad | `security` | Cadena de filtros, JWT, límites de intentos y de peticiones. |
| Errores | `exception` | Traducción de excepciones a respuestas JSON homogéneas. |
| Reportes | `report` | Generación de archivos Excel. |
| Programación | `scheduler` | Cancelación automática de préstamos no recogidos. |

Todas las respuestas usan el mismo envoltorio:

```json
{ "status": 200, "success": true, "message": "OK", "value": { } }
```

Los errores de validación agregan `errors` con el mensaje de cada campo.

## Modelo de dominio

```mermaid
stateDiagram-v2
    [*] --> PENDING_PICKUP: registro
    PENDING_PICKUP --> ACTIVE: recojo
    PENDING_PICKUP --> CANCELLED: cancelación manual o vencimiento del plazo
    ACTIVE --> RETURNED: devolución (a tiempo o tardía)
    RETURNED --> [*]
    CANCELLED --> [*]
```

| Entidad | Estados / valores |
|---|---|
| Equipo: disponibilidad | `AVAILABLE`, `LOANED`, `IN_MAINTENANCE`, `RETIRED` |
| Equipo: condición | `GOOD`, `WORN`, `DAMAGED` |
| Kit | `AVAILABLE`, `UNAVAILABLE`, `EMPTY` |
| Usuario | `ACTIVE`, `SUSPENDED` |

Reglas principales:

- Sólo se prestan equipos disponibles y no dañados; al reservarlos pasan a `LOANED`.
- Un equipo sólo puede pertenecer a un kit, y los equipos de un kit no cuentan para el límite de equipos sueltos.
- Un equipo prestado no se edita ni se elimina; uno dañado sólo puede pasar a mantenimiento o baja.
- Una reserva no recogida dentro del plazo se cancela automáticamente (revisión cada 5 minutos).

## Roles y permisos

| Acción | STUDENT / TEACHER | SUPERVISOR | ADMIN |
|---|:---:|:---:|:---:|
| Consultar catálogo | ✔ | ✔ | ✔ |
| Reservar préstamos | Sólo para sí | Para cualquiera | Para cualquiera |
| Ver y cancelar préstamos | Sólo los propios | Todos | Todos |
| Registrar entrega y devolución | | ✔ | ✔ |
| Gestionar equipos, kits y categorías | | ✔ | ✔ |
| Gestionar usuarios | | ✔ (salvo administradores) | ✔ |
| Editar configuración | | ✔ | ✔ |
| Exportar reportes | | ✔ | ✔ |
| Límites de préstamo | Por rol (configurable) | Sin límite | Sin límite |

## Endpoints

| Recurso | Ruta base | Operaciones |
|---|---|---|
| Autenticación | `/api/auth` | `POST /login`, `POST /register` (públicos) |
| Sesión | `/api/me` | Datos del usuario, `POST /profile` |
| Menús | `/api/menus` | Menú según rol |
| Roles | `/api/roles` | Listado y opciones |
| Usuarios | `/api/users` | CRUD, suspender, reactivar, exportar |
| Categorías | `/api/equipment-categories` | Listar, editar, eliminar, exportar |
| Equipos | `/api/equipments` | CRUD, opciones, exportar |
| Kits | `/api/kits` | CRUD, exportar |
| Préstamos | `/api/loans` | Listar, reservar, recojo, devolución, cancelar, reglas, exportar |
| Configuración | `/api/settings` | Consultar y actualizar |

Los listados son paginados (`page` desde 1, `size` hasta 100) y aceptan `search`. La especificación
completa (42 operaciones) está disponible en `/v3/api-docs` con `API_DOCS_ENABLED=true` y un token de `ADMIN`.

## Seguridad

Resumen de los controles; el detalle, con la revisión OWASP Top 10 y los escaneos con OWASP ZAP, está en
[docs/SEGURIDAD-OWASP.md](docs/SEGURIDAD-OWASP.md).

- **Autenticación**: JWT HMAC-SHA con emisor obligatorio y expiración; contraseñas con BCrypt y política
  de 8–72 caracteres con mayúscula, minúscula y número.
- **Fuerza bruta**: bloqueo de 15 minutos tras 5 intentos fallidos por email y límite de 20 peticiones
  por minuto por IP en `/api/auth/**`.
- **Autorización en dos capas**: reglas por URL y método en `SecurityConfig` (403 antes de leer el cuerpo) y
  `@PreAuthorize` en los controladores; reglas de dominio en los servicios (por ejemplo, un supervisor no
  puede editar a un administrador).
- **IDOR**: los préstamos se filtran por solicitante; un recurso ajeno responde igual que uno inexistente.
- **Cuentas**: los filtros bloquean a usuarios con perfil incompleto y dejan sólo lectura a los suspendidos.
- **Cabeceras**: CSP, HSTS, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`; CORS limitado al cliente web.
- **Errores**: mensajes genéricos sin trazas; el detalle sólo se registra en el log.

## Puesta en marcha

**Requisitos:** JDK 21, Maven 3.9+ y PostgreSQL 15 o superior, local o Supabase (los scripts se probaron con PostgreSQL 18).

```bash
# 1. Clonar
git clone https://github.com/K3EG4N/prestape-api.git
cd prestape-api

# 2. Crear la base con el esquema y los datos de prueba
createdb prestape
psql -d prestape -f database/schema.sql
psql -d prestape -f database/data.sql

# 3. Configurar (DB_URL=jdbc:postgresql://localhost:5432/prestape, DB_USER, DB_PASSWORD, JWT_SECRET)
cp .env.example .env

# 4. Ejecutar
mvn spring-boot:run
# o bien: mvn clean package && java -jar target/prestape-api-1.0.0.jar
```

Sin el paso 2, basta con una base vacía: Flyway aplica las migraciones al arrancar (sin datos de
prueba). Detalles en [database/README.md](database/README.md).

### Usuarios de prueba

Disponibles tras cargar `database/data.sql`:

| Rol | Email | Contraseña |
|---|---|---|
| ADMIN | `admin@prestape.test` | `Admin2026` |
| SUPERVISOR | `supervisor@prestape.test` | `Supervisor2026` |
| STUDENT | `estudiante1@prestape.test` | `Estudiante2026` |
| STUDENT | `estudiante2@prestape.test` | `Estudiante2026` |
| TEACHER | `docente@prestape.test` | `Docente2026` |

La API queda en `http://localhost:8080`. Comprobación rápida:

```bash
curl http://localhost:8080/actuator/health
```

Para producción se usa el perfil `prod` (`--spring.profiles.active=prod`), que exige todas las variables
sin valores por defecto. En `deploy/` hay una unidad de systemd y una configuración de nginx con TLS para
desplegar en un servidor propio.

## Configuración

| Variable | Descripción | Por defecto |
|---|---|---|
| `DB_URL` | URL JDBC de PostgreSQL | `jdbc:postgresql://localhost:5432/Prestape` |
| `DB_USER` / `DB_PASSWORD` | Credenciales de la base de datos | `postgres` / — |
| `DB_POOL_SIZE` | Conexiones máximas del pool | `10` |
| `JWT_SECRET` | Secreto HMAC del JWT, mínimo 32 bytes (`openssl rand -base64 48`) | — (obligatorio) |
| `JWT_EXPIRATION_MS` | Vigencia del token | `28800000` (8 h) |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos del cliente web | `http://localhost:5173` |
| `SERVER_PORT` | Puerto HTTP | `8080` |
| `APP_TIMEZONE` | Zona horaria de reglas y reportes | `America/Lima` |
| `REPORT_MAX_ROWS` | Filas máximas por exportación | `10000` |
| `API_DOCS_ENABLED` | Publica `/v3/api-docs` (sólo para ADMIN) | `false` |
| `LOG_PATH` / `LOG_LEVEL` | Carpeta y nivel de logs | `logs` / `INFO` |

El archivo `.env` se carga automáticamente y está excluido de git.

## Pruebas

```bash
mvn clean test        # pruebas unitarias y de seguridad
mvn verify            # además, informe de cobertura JaCoCo en target/site/jacoco/index.html
```

La suite tiene 65 pruebas con JUnit 5 y Mockito: reglas de préstamo, reportes, autenticación JWT,
límites de intentos y de peticiones, cabeceras de seguridad, control de acceso e IDOR. Cobertura
actual: 40 % de líneas (detalle y casos de prueba en [docs/pruebas.md](docs/pruebas.md)).

Además, `security/access_control_check.py` es una verificación de caja negra (43 comprobaciones de
IDOR y escalamiento de privilegios) que se ejecuta contra una API levantada **sobre una base de
pruebas**, nunca contra producción. Las instrucciones están en
[docs/SEGURIDAD-OWASP.md](docs/SEGURIDAD-OWASP.md#repetir-las-pruebas).

## Documentación

| Documento | Cómo obtenerlo |
|---|---|
| Javadoc | `mvn javadoc:javadoc` → `target/reports/apidocs/index.html` |
| Especificación OpenAPI | `GET /v3/api-docs` con `API_DOCS_ENABLED=true` y token de ADMIN |
| Seguridad y escaneos ZAP | [docs/SEGURIDAD-OWASP.md](docs/SEGURIDAD-OWASP.md) y `docs/zap/` |
| Requerimientos, trazabilidad, pruebas, planes de monitoreo y mantenimiento | [docs/](docs/README.md) |
| Base de datos: scripts, diccionario y modelo E-R | [database/](database/README.md), [diccionario](docs/diccionario-de-datos.md), [modelo E-R](docs/diagramas/modelo-er.md) |

## Integración y despliegue continuo

| Flujo | Disparador | Qué hace |
|---|---|---|
| `ci.yml` | Pull request a `dev` o `master` | Compila y ejecuta `mvn verify`; publica los resultados de pruebas. |
| `deploy.yml` | Push a `master` | Empaqueta la versión `1.0.<n>`, ejecuta las pruebas, crea una GitHub Release con el `.jar`, despliega en Azure App Service y verifica con un smoke test que `/actuator/health` esté `UP` y `/actuator/info` reporte la versión nueva. |
| `rollback.yml` | Manual, indicando la versión | Descarga el `.jar` de esa Release y lo vuelve a desplegar con el mismo smoke test. |

Dependabot propone cada semana actualizaciones de Maven y de GitHub Actions sobre la rama `dev`.

## Observabilidad

- **Logs**: consola y archivo rotativo diario (10 MB por archivo, 30 días, 1 GB en total), configurados en
  `logback-spring.xml`. Cada petición registra método, ruta, estado, duración y usuario, con un
  identificador que se devuelve en la cabecera `X-Request-Id` para correlacionar errores.
- **Actuator**: `/actuator/health` e `/actuator/info` (versión y commit) son públicos; `/actuator/prometheus`
  expone métricas HTTP con percentiles p95/p99 y requiere rol `ADMIN`.

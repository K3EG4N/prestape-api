# Plan y casos de prueba

## Plan

| Aspecto | Definición |
|---|---|
| Objetivo | Verificar las reglas de negocio de préstamos, los reportes y los controles de seguridad. |
| Niveles | Unitarias (servicios, entidades y reportes con Mockito), de componente web (`@WebMvcTest` con Spring Security) y de caja negra contra la API en ejecución. |
| Herramientas | JUnit 5, Mockito, Spring Security Test, JaCoCo, OWASP ZAP 2.17 y `security/access_control_check.py`. |
| Entorno | Pruebas automáticas sin base de datos (mocks). Caja negra y ZAP sobre una base PostgreSQL aislada con `database/schema.sql` y `data.sql`. |
| Criterio de aceptación | `mvn test` sin fallos; 0 alertas altas confirmadas en ZAP; 43/43 verificaciones de control de acceso. |
| Ejecución | `mvn clean verify` (también en cada pull request por GitHub Actions). |

## Resultados

Última ejecución (`mvn clean verify`, 29/11/2026): **65 pruebas, 0 fallos, 0 errores.**

### Cobertura (JaCoCo)

Informe HTML: `target/site/jacoco/index.html` tras `mvn verify`.

| Ámbito | Líneas | Ramas |
|---|---:|---:|
| **Total** | **40,3 %** | **31,2 %** |
| `report` | 98,9 % | 97,7 % |
| `security` | 81,4 % | 51,1 % |
| `exception` | 53,3 % | 75,0 % |
| `entity` | 50,7 % | 20,6 % |
| `service` | 24,6 % | 18,8 % |
| `controller` | 8,5 % | 0,0 % |
| `specifications` | 0,0 % | 0,0 % |

La cobertura se concentra en reportes, seguridad y reglas de préstamo. Están sin probar los servicios
de usuarios, equipos, kits y categorías, los controladores y los filtros dinámicos (Specifications).

## Casos de prueba

Resultado obtenido: **Correcto** en todos los casos automatizados de la última ejecución.

### Préstamos

| ID | RF | Prueba (clase) | Entrada | Resultado esperado |
|---|---|---|---|---|
| CP-PRE-01 | RF10 | `LoanServiceTest` | Estudiante reserva 1 equipo | Préstamo `PENDING_PICKUP`, código `PR-…`, equipo `LOANED` |
| CP-PRE-02 | RF10 | `LoanServiceTest` | 2 equipos (máximo del rol) | Préstamo registrado |
| CP-PRE-03 | RF10 | `LoanServiceTest` | 3 equipos | Rechazo: "como máximo 2 equipos sueltos" |
| CP-PRE-04 | RF10 | `LoanServiceTest` | Sin equipos ni kit | Rechazo: "Debe seleccionar al menos un equipo o un kit" |
| CP-PRE-05 | RF09, RF10 | `LoanServiceTest` | 1 equipo + kit de 3 | Préstamo con 4 ítems; el kit no cuenta para el límite |
| CP-PRE-06 | RF10 | `LoanServiceTest` | Recojo en 30 min | Rechazo: "al menos 1 h de anticipación" |
| CP-PRE-07 | RF10 | `LoanServiceTest` | Estudiante envía `requesterId` de otro | El solicitante guardado es el propio estudiante |
| CP-PRE-08 | RF11 | `LoanServiceTest` | Estudiante cancela préstamo ajeno | 404; el préstamo sigue pendiente |
| CP-PRE-09 | RF11 | `LoanServiceTest` | Solicitante cancela el suyo | Estado `CANCELLED` |
| CP-PRE-10 | RF12 | `LoanServiceTest` | Entrega con equipo `DAMAGED` | Rechazo: "No se puede entregar un equipo dañado" |
| CP-PRE-11 | RF13 | `LoanServiceTest` | Devolución después de la tolerancia | `RETURNED` con `returnedLate = true` |
| CP-PRE-12 | RF13 | `LoanTest` | Devolución justo en el límite de tolerancia | No es tardía |
| CP-PRE-13 | RF14 | `LoanServiceTest` | Reserva vencida sin recoger | `CANCELLED` y equipos liberados |
| CP-PRE-14 | RF15 | `SettingsServiceTest` | Usuario con dos roles con límites distintos | Se aplica el límite más permisivo |
| CP-PRE-15 | RF08, RF13 | `EquipmentTest` | Equipo dañado liberado de un préstamo | Pasa a `IN_MAINTENANCE` |
| CP-PRE-16 | RF10 | `LoanControllerTest` | `POST /api/loans` sin fechas | 400 con error por campo |
| CP-PRE-17 | RF12 | `LoanControllerTest` | Estudiante registra recojo | 403 |

### Reportes

| ID | RF | Prueba (clase) | Entrada | Resultado esperado |
|---|---|---|---|---|
| CP-REP-01 | RF07, RF16 | `CategoryExcelReportTest` | Lista de categorías | Hoja "Categorías", una fila por categoría, cantidad numérica |
| CP-REP-02 | RF08, RF16 | `EquipmentExcelReportTest` | Equipos con distintos estados | Etiquetas en español y fecha de registro |
| CP-REP-03 | RF09, RF16 | `KitExcelReportTest` | Kit con y sin equipos | Lista "código - nombre"; "Sin equipos" si está vacío |
| CP-REP-04 | RF16, RF17 | `LoanExcelReportTest` | Préstamos con varios equipos | Una fila por equipo con celdas combinadas; fechas en hora de Lima |
| CP-REP-05 | RF05, RF16 | `UserExcelReportTest` | Usuarios con y sin perfil | "Perfil incompleto" / "Suspendido"; columnas vacías sin perfil |
| CP-REP-06 | RF16 | `ExcelReportWriterTest` | Lista vacía, nulos, números, fechas | Encabezados, autofiltro, tipos correctos |
| CP-REP-07 | RF16 | `ExcelReportWriterTest` | Respuesta HTTP | Descarga XLSX con nombre `prefijo + fecha` |

### Seguridad

| ID | RF / RNF | Prueba | Entrada | Resultado esperado |
|---|---|---|---|---|
| CP-SEG-01 | RF02, RNF02 | `JwtAuthenticationTest` | Token firmado con otra clave | 401 |
| CP-SEG-02 | RF02, RNF02 | `JwtAuthenticationTest` | Token vencido | 401 |
| CP-SEG-03 | RF02, RNF03 | `LoginAttemptServiceTest` | 5 intentos fallidos | Bloqueo 15 min y liberación posterior |
| CP-SEG-04 | RNF03 | `LoginAttemptServiceTest` | Fallos antiguos sin bloqueo | Caducan y se purgan |
| CP-SEG-05 | RNF03 | `AuthRateLimitFilterTest` | 4 peticiones con límite 3 | 429 con `Retry-After`; otra IP no afectada |
| CP-SEG-06 | RF05, RNF02 | `ManagementRoutesSecurityTest` | Estudiante `POST /api/users` | 403 sin exponer validaciones |
| CP-SEG-07 | RF05, RNF02 | `UserServiceSecurityTest` | Supervisor edita a un admin | `AccessDeniedException` |
| CP-SEG-08 | RF01, RNF01 | Manual (curl/Postman) | Registro con contraseña `abcdef` | 400 "entre 8 y 72 caracteres" |
| CP-SEG-09 | RF01, RNF02 | `access_control_check.py` | Registro con `type=ADMIN` o campos `role`/`roles` | Rechazado o rol `STUDENT` |
| CP-SEG-10 | RNF02 | `access_control_check.py` | Token `alg=none` o alterado | 401 |
| CP-SEG-11 | RF17, RNF02 | `access_control_check.py` | Estudiante B contra préstamos de A; 23 rutas de gestión | Sin acceso (43/43) |
| CP-SEG-12 | RNF04 | `SecurityHeadersTest` | Petición HTTPS sin token | CSP, HSTS, `X-Frame-Options`, `nosniff` |
| CP-SEG-13 | RNF04 | `GlobalExceptionHandlerTest` | Query mal formada, Content-Type no soportado, error inesperado | 400, 415, 500 genérico |
| CP-SEG-14 | RNF04 | OWASP ZAP | Escaneo activo con OpenAPI como admin y estudiante | 0 alertas altas confirmadas, 0 respuestas 500 |

### Manual

| ID | RF | Pasos | Resultado esperado |
|---|---|---|---|
| CP-MAN-01 | RF04 | Iniciar sesión con `estudiante1` y con `admin` (datos de prueba) | Estudiante: Inicio, Préstamos, Catálogo. Admin: además Usuarios y Configuración |

## Pendiente

- Pruebas para RF03 (perfil incompleto) y RF06 (suspensión): hoy no tienen caso automatizado.
- Subir la cobertura de servicios y controladores para alcanzar el objetivo de RNF07 (≥ 60 % de líneas).

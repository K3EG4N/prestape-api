# Requerimientos

Requerimientos funcionales (RF) y no funcionales (RNF) del sistema, con el identificador que usan la
[matriz de trazabilidad](trazabilidad.md) y los [casos de prueba](pruebas.md).

> Esta lista se reconstruyó a partir de lo implementado en la API. Antes de pasarla al informe,
> compleméntala con la técnica de recolección usada (entrevista, encuesta u observación) y la persona
> o área que originó cada requerimiento.

Prioridad: **Alta** = sin él el sistema no cumple su objetivo; **Media** = necesario para operar
bien; **Baja** = mejora.

## Requerimientos funcionales

| ID | Requerimiento | Actor | Prioridad |
|---|---|---|---|
| RF01 | Registrar una cuenta como estudiante o docente con email y contraseña. | Estudiante, docente | Alta |
| RF02 | Iniciar sesión y mantener la sesión con un token. | Todos | Alta |
| RF03 | Completar el perfil personal (DNI, nombres, apellidos, celular) antes de usar el sistema. | Estudiante, docente | Alta |
| RF04 | Mostrar el menú y las pantallas según el rol del usuario. | Todos | Alta |
| RF05 | Gestionar usuarios: listar con filtros, crear con rol y editar datos. | Admin, supervisor | Alta |
| RF06 | Suspender y reactivar cuentas; un suspendido sólo puede consultar. | Admin, supervisor | Media |
| RF07 | Gestionar categorías de equipos. | Admin, supervisor | Media |
| RF08 | Gestionar equipos: código, serie, condición y disponibilidad. | Admin, supervisor | Alta |
| RF09 | Gestionar kits de equipos que se prestan juntos. | Admin, supervisor | Media |
| RF10 | Reservar un préstamo de equipos o de un kit dentro del horario, con anticipación y duración válidas y respetando los límites del rol. | Todos | Alta |
| RF11 | Cancelar un préstamo pendiente de recojo. | Solicitante, gestión | Alta |
| RF12 | Registrar la entrega de los equipos con su condición. | Admin, supervisor | Alta |
| RF13 | Registrar la devolución con la condición de cada equipo e indicar si fue tardía. | Admin, supervisor | Alta |
| RF14 | Cancelar automáticamente las reservas no recogidas dentro del plazo. | Sistema | Media |
| RF15 | Configurar horario de atención, reglas de préstamo y límites por rol. | Admin, supervisor | Media |
| RF16 | Exportar a Excel usuarios, equipos, categorías, kits y préstamos. | Admin, supervisor | Media |
| RF17 | Consultar préstamos: cada usuario los suyos; gestión, todos. | Todos | Alta |

## Requerimientos no funcionales

| ID | Tipo | Requerimiento | Métrica / criterio de aceptación | Prioridad |
|---|---|---|---|---|
| RNF01 | Seguridad | Contraseñas cifradas y política de complejidad. | BCrypt; 8–72 caracteres con mayúscula, minúscula y número. | Alta |
| RNF02 | Seguridad | Autenticación sin estado y autorización por rol. | JWT con expiración de 8 h; 403 en rutas no permitidas; sin IDOR (43/43 verificaciones). | Alta |
| RNF03 | Seguridad | Protección contra fuerza bruta. | Bloqueo 15 min tras 5 fallos por email; máximo 20 peticiones/min por IP en `/api/auth`. | Alta |
| RNF04 | Seguridad | Sin vulnerabilidades altas abiertas en OWASP ZAP. | 0 alertas altas confirmadas; 0 respuestas 500 en el escaneo. | Alta |
| RNF05 | Rendimiento | Listados paginados y exportaciones acotadas. | Página máx. 100 registros; exportación máx. 10 000 filas; p95 < 500 ms en listados. | Media |
| RNF06 | Disponibilidad | Verificación de salud tras cada despliegue. | `/actuator/health` = `UP` en el smoke test; rollback a una versión anterior. | Media |
| RNF07 | Mantenibilidad | Arquitectura en capas, documentada y probada. | Javadoc en clases principales; `mvn test` sin fallos; cobertura de líneas ≥ 60 % (actual 40 %). | Media |
| RNF08 | Trazabilidad | Registro de cada petición y de las operaciones de negocio. | Log con `X-Request-Id`, usuario, ruta, estado y duración; retención 30 días. | Media |
| RNF09 | Usabilidad | Mensajes de error claros en español. | Errores de validación por campo; mensajes de negocio legibles. | Media |
| RNF10 | Portabilidad | Configuración por entorno sin cambiar código. | Variables de entorno y perfil `prod`; sin credenciales en el repositorio. | Media |

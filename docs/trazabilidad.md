# Matriz de trazabilidad

Conecta cada requerimiento ([requerimientos.md](requerimientos.md)) con la pantalla del cliente web,
el endpoint y la clase que lo implementan y los casos de prueba ([pruebas.md](pruebas.md)) que lo
verifican.

Pantallas: rutas del cliente web [PrestaPe](https://github.com/K3EG4N/prestape).
**Pendiente** = la API lo implementa pero el cliente web aún no tiene la pantalla, o falta la prueba.

| RF | Pantalla | Endpoint | Clase | Casos de prueba |
|---|---|---|---|---|
| RF01 | `/register` | `POST /api/auth/register` | `AuthController`, `AuthService` | CP-SEG-08, CP-SEG-09 |
| RF02 | `/login` | `POST /api/auth/login` | `AuthService`, `JwtService`, `LoginAttemptService` | CP-SEG-01 a CP-SEG-05 |
| RF03 | Modal "Completar perfil" en `/` | `POST /api/me/profile` | `MeController`, `PersonService`, `IncompleteProfileFilter` | **Pendiente** |
| RF04 | Barra lateral | `GET /api/menus`, `GET /api/me` | `MenuController`, `MenuService` | CP-MAN-01 |
| RF05 | `/users` | `GET/POST/PUT /api/users` | `UserController`, `UserService` | CP-SEG-06, CP-SEG-07, CP-REP-05 |
| RF06 | `/users` (acciones) | `PUT /api/users/{id}/suspend`, `/reactivate` | `UserService`, `SuspendedAccountFilter` | **Pendiente** |
| RF07 | `/catalogs/categories` | `GET/PUT/DELETE /api/equipment-categories` | `EquipmentCategoryController`, `EquipmentCategoryService` | CP-REP-01 |
| RF08 | `/catalogs/equipment` | `GET/POST/PUT/DELETE /api/equipments` | `EquipmentController`, `EquipmentService`, `Equipment` | CP-PRE-15, CP-REP-02 |
| RF09 | `/catalogs/kits` | `GET/POST/PUT/DELETE /api/kits` | `KitController`, `KitService` | CP-PRE-05, CP-REP-03 |
| RF10 | `/loans` (**pendiente**) | `POST /api/loans` | `LoanController`, `LoanService` | CP-PRE-01 a CP-PRE-07, CP-PRE-16 |
| RF11 | `/loans` (**pendiente**) | `PUT /api/loans/{id}/cancel` | `LoanService` | CP-PRE-08, CP-PRE-09 |
| RF12 | `/loans` (**pendiente**) | `PUT /api/loans/{id}/pickup` | `LoanService` | CP-PRE-10, CP-PRE-17 |
| RF13 | `/loans` (**pendiente**) | `PUT /api/loans/{id}/return` | `LoanService`, `Loan` | CP-PRE-11, CP-PRE-12, CP-PRE-15 |
| RF14 | Sin pantalla (tarea programada) | — | `LoanAutoCancelJob`, `LoanService` | CP-PRE-13 |
| RF15 | `/settings` (**pendiente**) | `GET/PUT /api/settings` | `SettingsController`, `SettingsService` | CP-PRE-14 |
| RF16 | Botón "Exportar" en `/users` y `/catalogs/*` | `GET /api/*/export` | `*ExcelReport`, `ExcelReportWriter` | CP-REP-01 a CP-REP-07 |
| RF17 | Inicio (`/`) y `/loans` (**pendiente**) | `GET /api/loans` | `LoanService`, `LoanSpecifications` | CP-SEG-11 |

Requerimientos no funcionales de seguridad (RNF01–RNF04): CP-SEG-01 a CP-SEG-14 y el
[informe OWASP](SEGURIDAD-OWASP.md).

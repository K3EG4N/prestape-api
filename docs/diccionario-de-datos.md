# Diccionario de datos

Generado desde el esquema real (`database/schema.sql`). PK = clave primaria, FK = clave foránea,
UQ = único (en las tablas con borrado lógico, único sólo entre registros no eliminados).

## `users`

Cuentas de acceso. Contraseña cifrada con BCrypt; estado ACTIVE/SUSPENDED; borrado lógico.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `username` | varchar(60) | Sí | UQ |  |
| `email` | varchar(100) | No | UQ |  |
| `password` | varchar(255) | No |  |  |
| `created_at` | timestamptz | No |  |  |
| `updated_at` | timestamptz | No |  |  |
| `deleted_at` | timestamptz | Sí |  |  |
| `profile_completed` | boolean | No |  | false |
| `status` | varchar(20) | No |  | 'ACTIVE'::character varying |

## `roles`

Roles del sistema (ADMIN, SUPERVISOR, STUDENT, TEACHER) con nombre visible.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `name` | varchar(50) | No | UQ |  |
| `created_at` | timestamptz | No |  |  |
| `updated_at` | timestamptz | No |  |  |
| `deleted_at` | timestamptz | Sí |  |  |
| `external_name` | varchar(255) | No |  |  |

## `user_roles`

Relación N:M entre usuarios y roles.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `user_id` | bigint | No | PK, FK→users |  |
| `role_id` | bigint | No | PK, FK→roles |  |

## `people`

Perfil personal 1:1 con la cuenta (DNI, nombres, celular).

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `code` | varchar(6) | No | UQ |  |
| `document_number` | varchar(8) | No | UQ |  |
| `first_name` | varchar(100) | No |  |  |
| `middle_name` | varchar(50) | Sí |  |  |
| `paternal_surname` | varchar(100) | No |  |  |
| `maternal_surname` | varchar(50) | Sí |  |  |
| `phone` | varchar(9) | No |  |  |
| `user_id` | bigint | Sí | UQ, FK→users |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |

## `menus`

Opciones de navegación del cliente web.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `name` | varchar(255) | No |  |  |
| `position` | integer | No |  |  |
| `url` | varchar(255) | No |  |  |
| `icon` | varchar(255) | Sí |  |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |

## `menu_roles`

Menús visibles por rol (N:M).

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `menu_id` | bigint | No | PK, FK→menus |  |
| `role_id` | bigint | No | PK, FK→roles |  |

## `equipment_categories`

Categorías del inventario.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `name` | varchar(100) | No | UQ |  |
| `description` | varchar(255) | Sí |  |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |

## `equipments`

Equipos prestables: código, serie, condición y disponibilidad.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `name` | varchar(100) | No |  |  |
| `code` | varchar(7) | No | UQ |  |
| `serial_number` | varchar(50) | No | UQ |  |
| `description` | varchar(255) | Sí |  |  |
| `availability` | varchar(20) | No |  | 'AVAILABLE'::character varying |
| `equipment_condition` | varchar(20) | No |  | 'GOOD'::character varying |
| `condition_notes` | varchar(255) | Sí |  |  |
| `equipment_category_id` | bigint | No | FK→equipment_categories |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |

## `kits`

Grupos de equipos que se prestan juntos.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `name` | varchar(100) | No |  |  |
| `code` | varchar(7) | No | UQ |  |
| `description` | varchar(255) | Sí |  |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |

## `kit_items`

Equipos de cada kit; un equipo pertenece como máximo a un kit.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `kit_id` | bigint | No | PK, FK→kits |  |
| `equipment_id` | bigint | No | PK, FK→equipments, UQ |  |

## `loans`

Préstamos: solicitante, fechas programadas y reales, estado y responsables de registro, entrega y recepción.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `code` | varchar(7) | No | UQ |  |
| `requester_id` | bigint | No | FK→users |  |
| `kit_id` | bigint | Sí | FK→kits |  |
| `status` | varchar(20) | No |  | 'PENDING_PICKUP'::character varying |
| `scheduled_pickup_at` | timestamptz | No |  |  |
| `picked_up_at` | timestamptz | Sí |  |  |
| `scheduled_return_at` | timestamptz | No |  |  |
| `returned_at` | timestamptz | Sí |  |  |
| `cancelled_at` | timestamptz | Sí |  |  |
| `registered_by_id` | bigint | No | FK→users |  |
| `delivered_by_id` | bigint | Sí | FK→users |  |
| `received_by_id` | bigint | Sí | FK→users |  |
| `notes` | varchar(255) | Sí |  |  |
| `created_at` | timestamptz | No |  | now() |
| `updated_at` | timestamptz | No |  | now() |
| `deleted_at` | timestamptz | Sí |  |  |
| `returned_late` | boolean | No |  | false |

## `loan_items`

Equipos de cada préstamo con su condición al entregar y al devolver.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | bigint | No | PK |  |
| `loan_id` | bigint | No | UQ, FK→loans |  |
| `equipment_id` | bigint | No | UQ, FK→equipments |  |
| `pickup_condition` | varchar(20) | Sí |  |  |
| `return_condition` | varchar(20) | Sí |  |  |

## `system_settings`

Fila única con las reglas de préstamo (tolerancia, duración, anticipación, cancelación automática).

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `id` | smallint | No | PK | 1 |
| `tolerance_minutes` | integer | No |  | 45 |
| `max_duration_days` | integer | No |  | 3 |
| `min_advance_hours` | integer | No |  | 1 |
| `auto_cancel_hours` | integer | No |  | 2 |
| `updated_at` | timestamptz | No |  | now() |
| `updated_by_id` | bigint | Sí | FK→users |  |

## `business_hours`

Horario de atención por día de la semana.

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `day_of_week` | smallint | No | PK |  |
| `is_open` | boolean | No |  |  |
| `opens_at` | time | No |  |  |
| `closes_at` | time | No |  |  |

## `role_loan_limits`

Límites de préstamo por rol (equipos sueltos y préstamos abiertos).

| Columna | Tipo | Nulo | Claves | Por defecto |
|---|---|:---:|---|---|
| `role_id` | bigint | No | PK, FK→roles |  |
| `max_equipments` | integer | No |  |  |
| `max_active_loans` | integer | No |  |  |

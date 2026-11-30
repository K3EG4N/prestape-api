# Mapa de reportes

Todos los reportes respetan los filtros activos del listado, se generan con Apache POI y se descargan
como `reporte_<nombre>_<yyyyMMdd>.xlsx`. Límite: `REPORT_MAX_ROWS` filas (10 000 por defecto); si el
resultado lo supera se pide aplicar más filtros.

| Reporte | Usuario | Endpoint | Formato | Datos |
|---|---|---|---|---|
| Usuarios | Admin, supervisor | `GET /api/users/export` | Excel | Código, nombre completo, DNI, celular, correo, rol, estado, fecha de registro |
| Equipos | Admin, supervisor | `GET /api/equipments/export` | Excel | Código, nombre, serie, categoría, disponibilidad, condición, notas de condición, descripción, fecha de registro |
| Categorías | Admin, supervisor | `GET /api/equipment-categories/export` | Excel | Nombre, descripción, cantidad de equipos |
| Kits | Admin, supervisor | `GET /api/kits/export` | Excel | Código, nombre, disponibilidad, cantidad de equipos, equipos ("código - nombre"), descripción, fecha de registro |
| Préstamos | Admin, supervisor | `GET /api/loans/export` | Excel (una fila por equipo, celdas del préstamo combinadas) | Código, estado, solicitante, kit, equipos con su estado de recojo y devolución, fechas programadas y registradas, responsables de entrega, recepción y registro, cancelación, observaciones |
| Préstamos propios | Estudiante, docente | `GET /api/loans` | Pantalla | Sus préstamos con estado y fechas |
| Panel de inicio | Todos (vista por rol) | `GET /api/dashboard/admin` (**no existe**: se eliminó en el commit `25f0677`) | Pantalla | Gestión: estado del inventario, usuarios, devoluciones del día, equipos más prestados, tendencia. Solicitantes: préstamos activos, solicitudes y disponibilidad por categoría |

> El cliente web todavía llama a `/api/dashboard/admin`, que hoy responde 404: el panel de inicio de
> gestión no carga hasta restaurar el endpoint o retirar la pantalla.

Filtros disponibles por reporte: búsqueda por texto en todos; además, rol y estado (usuarios),
categoría, disponibilidad y condición (equipos), disponibilidad (kits) y estado y rangos de fechas de
recojo y devolución (préstamos).

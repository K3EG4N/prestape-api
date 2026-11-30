# Plan de mantenimiento

## Tipos de mantenimiento

| Tipo | Qué incluye en Prestape | Cómo se gestiona | Frecuencia |
|---|---|---|---|
| Correctivo | Errores reportados o detectados por las alertas (5xx, caídas) | Issue en GitHub → rama `fix/*` → PR a `dev` con prueba que reproduce el error → despliegue | Según incidencia; crítico < 24 h |
| Preventivo | Actualización de dependencias, revisión de logs y métricas, prueba de restauración de respaldos, escaneo OWASP ZAP | Dependabot (semanal), revisión de tablero, `scripts/restore-db.sh` en base de prueba | Semanal / mensual / por versión |
| Adaptativo | Cambios de reglas de préstamo, horario o límites; nuevas versiones de Java, Spring o PostgreSQL | Reglas y horario desde `/api/settings` sin desplegar; cambios de esquema con una migración Flyway nueva | Según necesidad |
| Perfectivo | Nuevas funcionalidades y mejoras de rendimiento o usabilidad | Rama `feature/*` → PR a `dev` → `master` | Por iteración |

## Respaldos de la base de datos

| Aspecto | Política |
|---|---|
| Herramienta | `pg_dump` en formato custom comprimido ([`scripts/backup-db.sh`](../scripts/backup-db.sh)) |
| Frecuencia | Diaria a las 02:00 (hora de menor uso) por cron |
| Retención | 30 días en el servidor; copia semanal fuera del servidor (almacenamiento en la nube) |
| Integridad | Cada respaldo se valida con `pg_restore --list` y se guarda su hash SHA-256 |
| Confidencialidad | Archivos con permisos `600` (contienen datos personales); credenciales en un archivo de entorno fuera del repositorio |
| Restauración | [`scripts/restore-db.sh`](../scripts/restore-db.sh) sobre una base vacía; Flyway valida el esquema al arrancar |
| Prueba de restauración | Mensual, en una base de prueba |
| Supabase | Revisar los respaldos automáticos del plan contratado; el respaldo propio no depende de ellos |
| Objetivos | Pérdida máxima de datos (RPO): 24 h. Tiempo de recuperación (RTO): 1 h |

Ambos scripts se probaron el 29/11/2026: respaldo de una base de prueba (44 KB) y restauración en una
base vacía con los mismos registros.

```cron
# /etc/cron.d/prestape  (usuario prestape)
0 2 * * *   prestape  /opt/prestape-api/scripts/backup-db.sh /etc/prestape-api/backup.env >> /var/log/prestape-backup.log 2>&1
0 3 * * 0   prestape  find /opt/prestape-api/logs -name '*.log.gz' -mtime +30 -delete
```

## Tareas programadas

| Tarea | Mecanismo | Frecuencia | Qué hace |
|---|---|---|---|
| Cancelación de reservas vencidas | `@Scheduled` en `LoanAutoCancelJob` | Cada 5 min | Cancela préstamos no recogidos dentro del plazo y libera sus equipos |
| Purga de intentos de login | `@Scheduled` en `LoginAttemptService` | Cada 15 min | Elimina de memoria los intentos fallidos vencidos |
| Respaldo de la base | cron + `backup-db.sh` | Diario, 02:00 | Respaldo con verificación y retención de 30 días |
| Rotación de logs | Logback | Diaria o cada 10 MB | Comprime y conserva 30 días (máx. 1 GB) |
| Actualización de dependencias | Dependabot | Semanal (lunes) | PR a `dev` con nuevas versiones de Maven y GitHub Actions |

## Despliegue de cambios y vuelta atrás

1. Toda modificación entra por pull request a `dev` y pasa CI (`mvn verify`).
2. El merge a `master` despliega la versión `1.0.n` con smoke test.
3. Si hay un problema, `rollback.yml` vuelve a desplegar la Release anterior. Las migraciones Flyway
   sólo agregan cambios; una corrección de esquema se hace con una migración nueva, nunca editando una existente.

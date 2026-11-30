# Plan de monitoreo

## Fuentes

| Fuente | Qué aporta | Dónde |
|---|---|---|
| Logback | Log por petición (método, ruta, estado, duración, usuario, `X-Request-Id`) y eventos de negocio y seguridad | `logs/prestape-api.log`, rotación diaria, 30 días |
| Spring Boot Actuator | Salud de la app y de la base (`/actuator/health`), versión y commit (`/actuator/info`) | Público: `health`, `info` |
| Micrometer + Prometheus | Métricas HTTP (con percentiles p95/p99), JVM, pool de conexiones Hikari, CPU | `/actuator/prometheus` (rol ADMIN) |
| Prometheus | Recolecta las métricas cada 30 s y evalúa reglas de alerta | [`deploy/monitoring/prometheus.yml`](../deploy/monitoring/prometheus.yml), [`alerts.yml`](../deploy/monitoring/alerts.yml) |
| Grafana | Tablero con disponibilidad, tráfico, latencia, errores y recursos | [`deploy/monitoring/grafana-dashboard.json`](../deploy/monitoring/grafana-dashboard.json) |
| GitHub Actions | Smoke test de salud y versión tras cada despliegue | `deploy.yml` |

## Métricas, umbrales y alertas

| Qué se monitorea | Métrica | Advertencia | Crítico | Acción | Responsable |
|---|---|---|---|---|---|
| Disponibilidad | `up{job="prestape-api"}` | — | 0 durante 2 min | Revisar logs y reiniciar el servicio; rollback si coincide con un despliegue | Responsable de operaciones |
| Errores del servidor | % de respuestas 5xx (`http_server_requests_seconds_count{status=~"5.."}`) | > 1 % en 5 min | > 5 % en 5 min | Buscar el `requestId` en el log y corregir | Desarrollador de turno |
| Latencia | p95 de `http_server_requests_seconds` | > 500 ms | > 2 s en 10 min | Revisar consultas lentas y pool de conexiones | Desarrollador de turno |
| Memoria JVM | `jvm_memory_used_bytes{area="heap"}` / máximo | > 80 % | > 90 % en 10 min | Analizar fuga o aumentar `-Xmx` | Responsable de operaciones |
| Conexiones a BD | `hikaricp_connections_pending` | > 0 durante 5 min | > 5 durante 5 min | Revisar transacciones largas o subir `DB_POOL_SIZE` | Responsable de operaciones |
| CPU | `process_cpu_usage` | > 70 % | > 90 % en 10 min | Revisar carga y escalar | Responsable de operaciones |
| Seguridad | Líneas `WARN` de bloqueo de cuenta y de límite por IP en el log | > 20 por hora | > 100 por hora | Revisar IPs y considerar bloqueo en nginx | Responsable de seguridad |
| Cancelación automática | Log "Préstamos sin recoger cancelados automáticamente" | — | Sin ejecución en 30 min | Verificar que la tarea programada siga activa | Desarrollador de turno |

Las alertas de Prometheus se envían por Alertmanager al correo o canal del equipo; los responsables
se asignan por nombre en el informe.

## Puesta en marcha

1. Prometheus con `deploy/monitoring/prometheus.yml` y `alerts.yml` en el mismo servidor de la API.
2. Grafana con Prometheus como fuente de datos; importar `grafana-dashboard.json`.
3. `/actuator/prometheus` exige rol ADMIN. Para que Prometheus pueda leerlo hay dos opciones:
   enviar un token de servicio en `authorization` (requiere un token de larga duración) o permitir
   ese endpoint sólo desde `127.0.0.1` en `SecurityConfig`. **Decisión pendiente.**

## Revisión

Semanal: tablero de Grafana y alertas disparadas. Tras cada despliegue: smoke test y errores 5xx de
la primera hora.

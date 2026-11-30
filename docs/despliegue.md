# Despliegue

## Construcción con Maven

```bash
mvn clean package                     # compila, ejecuta las pruebas y genera el JAR
mvn clean package -DskipTests         # sólo empaqueta (lo usa el pipeline tras la etapa de pruebas)
mvn clean package -Drevision=1.0.12   # fija la versión del artefacto
```

Artefacto: `target/prestape-api-<versión>.jar`, un JAR ejecutable de Spring Boot con Tomcat embebido.
`spring-boot-maven-plugin` agrega `build-info` y el plugin `git-commit-id` añade el commit, que se
publican en `/actuator/info`.

```bash
java -jar target/prestape-api-1.0.0.jar --spring.profiles.active=prod
```

## Configuración del servidor

| Aspecto | Valor |
|---|---|
| Puerto | `SERVER_PORT` (8080 por defecto) |
| Perfiles | Por defecto: desarrollo, con valores por defecto. `prod`: todas las variables son obligatorias y OpenAPI desactivado |
| Variables de entorno | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `SERVER_PORT` y opcionales (ver [README](../README.md#configuración)) |
| Secretos | Nunca en el repositorio: `.env` local excluido de git; en Azure, *Application settings*; en servidor propio, `/etc/prestape-api/prestape-api.env` con permisos `600` |
| Java | JDK 21 |
| Memoria | `-Xms256m -Xmx768m` (servidor propio) |

## Producción: Azure App Service (GitHub Actions)

Flujo [`deploy.yml`](../.github/workflows/deploy.yml), al hacer push a `master`:

```mermaid
flowchart LR
    B["Build<br/>mvn clean package<br/>versión 1.0.n"] --> Q["QA<br/>mvn test"] --> R["Release<br/>GitHub Release v1.0.n<br/>con el JAR"] --> D["Deploy<br/>Azure App Service"] --> S["Smoke test<br/>health = UP y<br/>versión = 1.0.n"]
```

Si el smoke test falla, el despliegue se marca como fallido. [`rollback.yml`](../.github/workflows/rollback.yml)
vuelve a desplegar el JAR de cualquier Release anterior indicando su versión.

## Alternativa: servidor propio (Linux)

En [`deploy/`](../deploy):

- `prestape-api.service`: unidad de systemd que ejecuta el JAR con el usuario `prestape`, perfil `prod`
  y reinicio automático ante fallos.
- `nginx.conf`: proxy inverso con TLS 1.2/1.3 (Let's Encrypt), redirección de HTTP a HTTPS, HSTS y
  `/actuator/` restringido a localhost salvo `health`.

```bash
sudo cp target/prestape-api-1.0.0.jar /opt/prestape-api/prestape-api.jar
sudo systemctl restart prestape-api
curl -s https://api.prestape.pe/actuator/health
```

## Evidencia para el informe

Agregar capturas de: la ejecución de `mvn clean package`, el JAR generado, una ejecución exitosa del
flujo *Despliegue a producción* en GitHub Actions, la Release creada y la app respondiendo
`/actuator/health` en Azure.

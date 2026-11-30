# Documentación del proyecto

Documentos técnicos de Prestape API organizados según las unidades del curso. El informe final en
Word/PDF se arma a partir de ellos y se agrega en esta carpeta como `Informe-Final.pdf`.

| Unidad | Documento | Contenido |
|---|---|---|
| U1 | [requerimientos.md](requerimientos.md) | RF y RNF con ID, actor, prioridad y criterio medible |
| U2 | [diagramas/modelo-er.md](diagramas/modelo-er.md) | Modelo entidad-relación (generado del esquema real) |
| U2 | [diccionario-de-datos.md](diccionario-de-datos.md) | 15 tablas con tipos, nulos, claves y valores por defecto |
| U2 | [../database/](../database) | `schema.sql`, `data.sql`, `security.sql` y usuarios de prueba |
| U2 | [reportes.md](reportes.md) | Mapa de reportes: usuario, datos y formato |
| U2 | [diagramas/estados-prestamo.md](diagramas/estados-prestamo.md) | Ciclo de vida del préstamo |
| U2 | Javadoc | `mvn javadoc:javadoc` → `target/reports/apidocs/index.html` |
| U3 | [arquitectura.md](arquitectura.md) | MVC + Repository, paquetes, SOLID y TDD con código real, librerías |
| U4 | [pruebas.md](pruebas.md) | Plan, casos de prueba trazables a RF y cobertura JaCoCo |
| U4 | [SEGURIDAD-OWASP.md](SEGURIDAD-OWASP.md) | OWASP Top 10, escaneos ZAP antes/después y controles |
| U4 | [zap/](zap) | Informes HTML/JSON de OWASP ZAP |
| U4 | [despliegue.md](despliegue.md) | Maven, artefacto, configuración, Azure y servidor propio |
| U4 | [plan-monitoreo.md](plan-monitoreo.md) | Métricas, umbrales, alertas y responsables; [configuración](../deploy/monitoring) |
| U4 | [plan-mantenimiento.md](plan-mantenimiento.md) | Tipos de mantenimiento, respaldos, tareas programadas y [scripts](../scripts) |
| Cierre | [trazabilidad.md](trazabilidad.md) | RF → pantalla → endpoint/clase → caso de prueba |

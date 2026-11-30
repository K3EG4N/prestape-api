# Arquitectura

## MVC con capa Repository

La API es el **Modelo** y el **Controlador** del patrón MVC; la **Vista** es el cliente web en React
([PrestaPe](https://github.com/K3EG4N/prestape)), que consume JSON.

```mermaid
flowchart TB
    subgraph Vista["Vista · cliente web React"]
        UI["Pantallas: login, usuarios, catálogo, préstamos"]
    end
    subgraph API["prestape-api · Spring Boot"]
        F["Filtros de seguridad<br/>límite por IP · JWT · log · perfil · suspensión"]
        C["Controller<br/>@RestController + @PreAuthorize"]
        S["Service<br/>reglas de negocio · @Transactional"]
        R["Repository (DAO)<br/>Spring Data JPA + Specifications"]
        M["Model<br/>entidades JPA · DTO (records)"]
        X["Report<br/>Apache POI"]
        J["Scheduler<br/>@Scheduled"]
    end
    DB[("PostgreSQL<br/>Flyway")]
    UI -- "HTTPS / JSON + JWT" --> F --> C --> S --> R --> DB
    S --> X
    J --> S
    C -. usa .-> M
    S -. usa .-> M
    R -. usa .-> M
```

## Paquetes

```text
com.prestape
├── config           Propiedades tipadas (@ConfigurationProperties) y @EnableScheduling
├── constants        Constantes de dominio (límites, prefijos de códigos, ordenamientos)
├── controller       Endpoints REST: entrada, validación y autorización
├── dto              Objetos de transferencia (records): request, response, common, types
├── entity           Entidades JPA y enumeraciones de estado
├── exception        Excepciones de negocio y manejador global de errores
├── report           Reportes Excel (Apache POI)
├── repository       Interfaces Spring Data JPA (patrón DAO/Repository)
├── scheduler        Tareas programadas
├── security         Spring Security: filtros, JWT, límites de intentos y peticiones
├── service          Lógica de negocio y transacciones
├── specifications   Filtros dinámicos con JPA Criteria (búsqueda y filtros de listados)
└── util             Utilidades (búsqueda sin tildes, generación de códigos, texto)
```

## Principios SOLID con código del proyecto

**Responsabilidad única (S).** Cada reporte se divide en dos clases: `ExcelReportWriter` sólo sabe
escribir hojas XLSX; `CategoryExcelReport` sólo decide qué columnas tiene el reporte de categorías.
Cambiar el formato de las celdas no toca los reportes, y agregar una columna no toca el escritor.

```java
public ReportFileConfiguration generate(List<EquipmentCategoryListResponse> categories) {
    return writer.write("Categorías", "reporte_categorias_", columns(), categories);
}
```

**Abierto/cerrado (O).** `ExcelReportWriter` está cerrado a modificaciones y abierto a extensión:
un reporte nuevo sólo declara sus columnas con `ExcelColumnConfiguration`.

```java
public record ExcelColumnConfiguration<T>(String header, Function<T, Object> value, String format) { }

new ExcelColumnConfiguration<>("Cantidad de equipos", EquipmentCategoryListResponse::equipmentCount)
```

**Sustitución de Liskov (L).** `CustomUserDetails` extiende `org.springframework.security.core.userdetails.User`
y se usa en cualquier lugar donde Spring Security espera un `UserDetails` (autenticación, filtros,
`@AuthenticationPrincipal`) sin romper su comportamiento; sólo agrega id, suspensión y perfil.

**Segregación de interfaces (I).** Los repositorios combinan interfaces pequeñas según lo que
necesitan: `EquipmentRepository extends JpaRepository<Equipment, Long>, JpaSpecificationExecutor<Equipment>`;
los que no filtran dinámicamente no heredan `JpaSpecificationExecutor`.

**Inversión de dependencias (D).** Los servicios reciben abstracciones por constructor:
`AuthService` depende de `PasswordEncoder`, `AuthenticationManager` y repositorios (interfaces), no
de `BCryptPasswordEncoder` ni de implementaciones JPA. Por eso las pruebas los reemplazan con Mockito.

## TDD con código del proyecto

La regla RN-03 ("un estudiante lleva como máximo 2 equipos sueltos") está especificada como casos
de prueba con valores límite, que definen el comportamiento esperado de `LoanService.validateLimits`:

```java
@ParameterizedTest(name = "{0}")
@CsvSource(delimiter = '|', textBlock = """
        CP-01 · Válido: 1 equipo                    | 1 |
        CP-02 · Valor límite: 2 equipos (máximo)    | 2 |
        CP-03 · Valor límite: 3 equipos (excede)    | 3 | El solicitante puede llevar como máximo 2 equipos sueltos; usa un kit para llevar más
        CP-04 · Inválido: sin equipos ni kit        | 0 | Debe seleccionar al menos un equipo o un kit
        """)
void looseEquipmentLimit(String caseId, int quantity, String expectedError) { … }
```

Ciclo TDD sobre esta regla: **rojo** (CP-03 falla mientras no existe el límite) → **verde** (se
agrega la validación mínima) → **refactor** (el límite se lee de la configuración por rol con
`SettingsService.limitFor`, sin cambiar las pruebas). Los casos están en
[`LoanServiceTest`](../src/test/java/com/prestape/service/LoanServiceTest.java).

## Librerías Java (pom.xml)

| Librería | Para qué | Dónde |
|---|---|---|
| Apache POI (`poi-ooxml` 5.4) | Exportar reportes a Excel | `report/ExcelReportWriter` |
| Logback + SLF4J | Logs en consola y archivo rotativo con `requestId` | `logback-spring.xml`, todas las capas |
| JJWT 0.12 | Firmar y validar tokens JWT | `security/JwtService` |
| Flyway | Migraciones versionadas del esquema | `db/migration/V1…V18` |
| Spring Data JPA + Hibernate | Repositorios y filtros dinámicos | `repository`, `specifications` |
| Bean Validation | Validación declarativa de la entrada | DTO `request` |
| Micrometer + Prometheus | Métricas HTTP y de la JVM | `/actuator/prometheus` |
| springdoc-openapi | Especificación OpenAPI para pruebas de seguridad | `/v3/api-docs` |
| Lombok | Reducir código repetitivo en entidades | `entity` |

```java
// Logback: cada operación de negocio queda registrada con el requestId de la petición
log.info("Préstamo registrado: loanId={}, code={}, items={}", saved.getId(), saved.getCode(), equipments.size());
```

## Seguridad

Resumen en el [README](../README.md#seguridad); detalle y escaneos en [SEGURIDAD-OWASP.md](SEGURIDAD-OWASP.md).

# SPEC: kson portfolio-api v1

Backend for the portfolio site kson.nu. Base package: `nu.kson.portfolio`.
Paths below use `M/` = `src/main/java/nu/kson/portfolio/` and `T/` = `src/test/java/nu/kson/portfolio/`.

## 1. Shared domain

`domain/DomainValidationException` extends `RuntimeException`.
Constructor `(String field, String message)`. `getField()` returns field, `getMessage()` returns message.
All domain validation errors throw this exception with the field name given in this spec.

## 2. Projects

### 2.1 Domain (`domain/project`)

**Slug** `record Slug(String value)`, factory `Slug.of(String)` (same validation as constructor).
- Regex `^[a-z0-9]+(-[a-z0-9]+)*$`, length 3 to 60. Otherwise field `slug`.
- `toString()` returns `value`.

**ProjectStatus** enum: `ACTIVE`, `IN_PROGRESS`, `ARCHIVED`.

**ProjectDetails** record:
`(String title, String summary, String description, List<String> techStack, URI repoUrl, URI demoUrl, ProjectStatus status, boolean featured, int sortOrder)`
Compact constructor normalizes and validates:
| Field | Rule | Error field |
|---|---|---|
| title | trimmed, not blank, max 100 chars | `title` |
| summary | trimmed, not blank, max 300 | `summary` |
| description | null becomes "", max 5000 | `description` |
| techStack | null becomes empty list; max 10 items; each item trimmed, not blank, max 30; stored with `List.copyOf` | `techStack` |
| repoUrl, demoUrl | may be null; if present scheme must be `https` and host not null | `repoUrl` / `demoUrl` |
| status | not null | `status` |
| sortOrder | >= 0 | `sortOrder` |

**Project** record: `(UUID id, Slug slug, ProjectDetails details, Instant createdAt, Instant updatedAt)`
- All components not null (error field = component name). `updatedAt` not before `createdAt` (field `updatedAt`).
- `static Project create(UUID id, Slug slug, ProjectDetails details, Instant now)`: createdAt = updatedAt = now.
- `Project update(ProjectDetails newDetails, Instant now)`: keeps id, slug, createdAt; sets details and updatedAt = now.
- `boolean isPubliclyVisible()`: status is not `ARCHIVED`.
- `static final Comparator<Project> DISPLAY_ORDER`: featured first, then sortOrder ascending, then title case-insensitive ascending.

### 2.2 Application (`application/project`)

Port out `port/out/ProjectRepository`:
```java
Optional<Project> findBySlug(Slug slug);
List<Project> findAll();
boolean existsBySlug(Slug slug);
Project save(Project project);   // insert or update by id, returns the saved project
void deleteBySlug(Slug slug);
```
Port in `port/in/ProjectQueryUseCase`:
```java
List<Project> listPublicProjects();        // visible only, DISPLAY_ORDER
Project getPublicProject(Slug slug);       // missing or ARCHIVED -> ProjectNotFoundException
```
Port in `port/in/ProjectAdminUseCase`:
```java
List<Project> listAllProjects();                          // all, DISPLAY_ORDER
Project createProject(Slug slug, ProjectDetails details); // duplicate -> SlugAlreadyExistsException
Project updateProject(Slug slug, ProjectDetails details); // missing -> ProjectNotFoundException
void deleteProject(Slug slug);                            // missing -> ProjectNotFoundException
```
Exceptions (both extend `RuntimeException`, both have `getSlug()`):
- `ProjectNotFoundException(Slug slug)`, message `Project not found: <slug>`
- `SlugAlreadyExistsException(Slug slug)`, message `Slug already exists: <slug>`

`ProjectService(ProjectRepository repository, Clock clock, Supplier<UUID> idGenerator)` implements both use cases. Time = `clock.instant()`, new ids from `idGenerator.get()`.

### 2.3 Persistence (`adapter/out/persistence`)

Flyway file `src/main/resources/db/migration/V1__create_project_table.sql`:
```sql
create table project (
    id          uuid primary key,
    slug        varchar(60)  not null unique,
    title       varchar(100) not null,
    summary     varchar(300) not null,
    description text         not null default '',
    tech_stack  text[]       not null default '{}',
    repo_url    varchar(500),
    demo_url    varchar(500),
    status      varchar(20)  not null,
    featured    boolean      not null default false,
    sort_order  integer      not null default 0,
    created_at  timestamp with time zone not null,
    updated_at  timestamp with time zone not null
);
```
`ProjectJpaEntity`: `@Entity @Table(name = "project")`, imports from `jakarta.persistence`.
Fields: `UUID id` (`@Id`, assigned, no generator), `String slug`, `String title`, `String summary`, `String description`,
`List<String> techStack` with `@JdbcTypeCode(SqlTypes.ARRAY)` and `@Column(name = "tech_stack", columnDefinition = "text[]")`
(`org.hibernate.annotations.JdbcTypeCode`, `org.hibernate.type.SqlTypes`),
`String repoUrl`, `String demoUrl`, `ProjectStatus status` with `@Enumerated(EnumType.STRING)`,
`boolean featured`, `int sortOrder`, `Instant createdAt`, `Instant updatedAt`.
Protected no-arg constructor, public all-args constructor in the field order above, public getters.

`ProjectJpaRepository extends JpaRepository<ProjectJpaEntity, UUID>`: `Optional<ProjectJpaEntity> findBySlug(String slug)`, `boolean existsBySlug(String slug)`, `void deleteBySlug(String slug)`.

`ProjectEntityMapper` (final class, static methods): `toEntity(Project)`, `toDomain(ProjectJpaEntity)`. URI <-> String with `toString()` / `URI.create`, null stays null.

`ProjectPersistenceAdapter` `@Component` implements `ProjectRepository`, uses the JPA repository and mapper. `deleteBySlug` is `@Transactional`.

## 3. Homelab summary

### 3.1 Domain (`domain/homelab`)

- `SensorReading(String entityId, String label, String value, String unit)`: entityId and label not blank (fields `entityId`, `label`); value null becomes `"unknown"`; unit null becomes `""`.
- `ClusterStatus(int nodesReady, int nodesTotal, int podsRunning, double cpuUsagePercent)`: all >= 0; nodesReady <= nodesTotal (field `nodesReady`); cpu between 0 and 100 (field `cpuUsagePercent`).
- `HomelabStatus` enum: `ONLINE`, `DEGRADED`, `OFFLINE`.
- `HomelabSummary(HomelabStatus status, List<SensorReading> sensors, ClusterStatus cluster, Instant fetchedAt, boolean stale)`: status and fetchedAt not null; sensors null becomes empty, stored with `List.copyOf`; cluster may be null.
  - `static HomelabSummary offline(Instant now)`: OFFLINE, empty sensors, null cluster, now, stale false.
  - `HomelabSummary asStale()`: same sensors, cluster, fetchedAt; status OFFLINE; stale true.

### 3.2 Application (`application/homelab`)

- `port/out/SensorReader`: `List<SensorReading> readSensors();`
- `port/out/ClusterStatusReader`: `ClusterStatus readClusterStatus();`
- `port/out/SourceUnavailableException(String message, Throwable cause)` extends `RuntimeException`. Adapters throw it when a source cannot be read.
- `port/in/GetHomelabSummaryUseCase`: `HomelabSummary getSummary();`

`HomelabSummaryService(SensorReader sensors, ClusterStatusReader cluster, Clock clock, Duration cacheTtl)` implements the use case. `getSummary()` is `synchronized`.
1. If a cached summary exists and `now - cachedAt < cacheTtl`: return it without calling the readers.
2. Otherwise call both readers. ANY `RuntimeException` from a reader counts as failure.
   - both ok: ONLINE, data, fetchedAt now, stale false
   - one fails: DEGRADED, the failed part empty (sensors) or null (cluster)
   - both fail and an earlier ONLINE/DEGRADED summary exists: `lastSuccessful.asStale()`
   - both fail and nothing earlier: `HomelabSummary.offline(now)`
3. Cache the result (also failures) with cachedAt = now. Remember the last ONLINE/DEGRADED summary separately.

### 3.3 Home Assistant adapter (`adapter/out/homeassistant`)

`HomeAssistantProperties` `@ConfigurationProperties("homelab.home-assistant")` record:
`(URI baseUrl, String token, Duration timeout, List<Sensor> sensors)`, nested `record Sensor(String entityId, String label)`.
Compact constructor: timeout null becomes 2 seconds, sensors null becomes empty list.

`HaStateResponse(String entity_id, String state, Map<String, Object> attributes)` (snake_case names on purpose, no annotations).

`HomeAssistantSensorReader` `@Component` implements `SensorReader`. Constructor takes `HomeAssistantProperties` and builds a `RestClient`:
`SimpleClientHttpRequestFactory` with connect and read timeout = `timeout`, `baseUrl`, default header `Authorization: Bearer <token>`.
`readSensors()` for each configured sensor, in order:
- `GET /api/states/{entityId}` via `.uri("/api/states/{id}", entityId)`
- 200: `SensorReading(entityId, label from config, state, attributes.unit_of_measurement as String or null)`
- 404: skip this sensor
- any other error, connection failure or timeout: throw `SourceUnavailableException`
- no configured sensors: return empty list without HTTP calls

### 3.4 Prometheus adapter (`adapter/out/prometheus`)

`PrometheusProperties` `@ConfigurationProperties("homelab.prometheus")` record:
`(URI baseUrl, Duration timeout, Queries queries)`, nested `record Queries(String nodesReady, String nodesTotal, String podsRunning, String cpuUsagePercent)`. timeout null becomes 2 seconds.

`PrometheusQueryResponse(String status, Data data)`, nested `Data(String resultType, List<Result> result)`, `Result(Map<String, String> metric, List<Object> value)`.

`PrometheusClusterStatusReader` `@Component` implements `ClusterStatusReader`. RestClient built like 3.3 but without auth header.
For each of the 4 queries: `GET` with `.uri("/api/v1/query?query={q}", query)` (template variable so braces and quotes get encoded).
- value = `Double.parseDouble(String.valueOf(result.get(0).value().get(1)))`; empty result list gives 0
- status not `success`, HTTP error, timeout or unparsable number: throw `SourceUnavailableException`
- map: ints with `Math.round`, cpu clamped to 0..100, nodesReady clamped to at most nodesTotal

### 3.5 Wiring (`config`)

- `HomelabProperties` `@ConfigurationProperties("homelab")` record `(Duration cacheTtl)`, null becomes 30 seconds.
- `ApplicationConfig` `@Configuration`: beans `Clock clock()` = `Clock.systemUTC()`,
  `ProjectService projectService(ProjectRepository, Clock)` with `UUID::randomUUID`,
  `HomelabSummaryService homelabSummaryService(SensorReader, ClusterStatusReader, Clock, HomelabProperties)`.
- `PortfolioApiApplication` already has `@ConfigurationPropertiesScan` (added during setup), so all `@ConfigurationProperties` records are picked up.

## 4. REST API (`adapter/in/web`)

All errors are `ProblemDetail` (RFC 9457) from `ApiExceptionHandler` (`@RestControllerAdvice`):
| Exception | Status | title | extra property |
|---|---|---|---|
| DomainValidationException | 400 | `Validation failed` | `field` |
| ProjectNotFoundException | 404 | `Not found` | |
| SlugAlreadyExistsException | 409 | `Conflict` | |
`detail` = exception message.

### DTOs
`ProjectResponse(String slug, String title, String summary, String description, List<String> techStack, String repoUrl, String demoUrl, String status, boolean featured, int sortOrder, Instant createdAt, Instant updatedAt)`. The id is never exposed.

`ProjectRequest(String slug, String title, String summary, String description, List<String> techStack, String repoUrl, String demoUrl, String status, Boolean featured, Integer sortOrder)`.

`ProjectWebMapper` (final class, static): `toResponse(Project)`, `toSlug(String)`, `toDetails(ProjectRequest)`:
status null or not an exact enum name: `DomainValidationException("status", ...)`; featured null = false; sortOrder null = 0;
url null or blank = null, else `URI.create`, `IllegalArgumentException` becomes `DomainValidationException` with field `repoUrl`/`demoUrl`.

### Endpoints
| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/api/projects` | 200, list of public projects | |
| GET | `/api/projects/{slug}` | 200 | 400 invalid slug, 404 missing/archived |
| GET | `/api/admin/projects` | 200, all projects | |
| POST | `/api/admin/projects` | 201, `Location: /api/projects/{slug}`, body | 400, 409 |
| PUT | `/api/admin/projects/{slug}` | 200, body (slug in body ignored) | 400, 404 |
| DELETE | `/api/admin/projects/{slug}` | 204 | 404 |
| GET | `/api/homelab/summary` | 200, `Cache-Control: max-age=30, public` | never fails |

Admin endpoints are unprotected in v1. Authentication comes in a later phase. Do not deploy publicly before that.

`HomelabSummaryResponse(String status, Instant fetchedAt, boolean stale, List<Sensor> sensors, Cluster cluster)`,
nested `Sensor(String label, String value, String unit)` (no entityId), `Cluster(int nodesReady, int nodesTotal, int podsRunning, double cpuUsagePercent)`, cluster null when missing.

### CORS (`config/WebConfig`, `config/CorsProperties`)
`CorsProperties` `@ConfigurationProperties("app.cors")` record `(List<String> allowedOrigins)`, null becomes empty.
`WebConfig implements WebMvcConfigurer`: mapping `/api/**`, origins from properties, methods GET, POST, PUT, DELETE, allowCredentials true.

## 5. Actuator
Only `/actuator/health` is exposed (already configured in `application.yaml`).

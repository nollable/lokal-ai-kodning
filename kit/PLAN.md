# PLAN: portfolio-api v1

The loop script picks the first unchecked task (`### [ ]`), and checks it off when the build is green.
Every task: write the tests for the listed behaviours AND the production code. Done when `mvnw.cmd -B -q verify` passes.
Never edit files not listed under **Files**.
From T11 on, files may start as skeletons from `blocks/` (replace every TODO(loop)). Files under **Given tests:** are complete, read-only tests written in advance.

---

### [ ] T01: DomainValidationException and Slug
SPEC: sections 1 and 2.1 (Slug)
**Files:**
- `src/main/java/nu/kson/portfolio/domain/DomainValidationException.java`
- `src/main/java/nu/kson/portfolio/domain/project/Slug.java`
- `src/test/java/nu/kson/portfolio/domain/project/SlugTest.java`

**Behaviours (one test each):**
- `Slug.of("kson-rental").value()` is `kson-rental`, and `toString()` returns `kson-rental`
- accepts `abc`, `a1-b2` and a 60 character slug
- rejects null, `""`, `ab`, a 61 character slug, `Kson`, `kson_rental`, `-kson`, `kson-`, `kson--rental`, `kson rental`; each throws DomainValidationException with `getField()` = `slug`
- two slugs with the same value are equal

---

### [ ] T02: ProjectStatus and ProjectDetails
SPEC: section 2.1 (ProjectStatus, ProjectDetails)
**Files:**
- `src/main/java/nu/kson/portfolio/domain/project/ProjectStatus.java`
- `src/main/java/nu/kson/portfolio/domain/project/ProjectDetails.java`
- `src/test/java/nu/kson/portfolio/domain/project/ProjectDetailsTest.java`

**Behaviours (one test each):**
- valid input creates details; title and summary are trimmed
- blank title, title of 101 chars: field `title`
- blank summary, summary of 301 chars: field `summary`
- null description becomes `""`; description of 5001 chars: field `description`
- null techStack becomes empty list; 11 items, a blank item or a 31 char item: field `techStack`
- techStack items are trimmed and the list is unmodifiable
- repoUrl `http://github.com/x`: field `repoUrl`; demoUrl `http://kson.nu`: field `demoUrl`; `https://github.com/nollable/x` and null are accepted. Do not write tests for a missing host and do not use `URI.create("https://")`
- null status: field `status`; sortOrder -1: field `sortOrder`

---

### [ ] T03: Project aggregate
SPEC: section 2.1 (Project)
**Files:**
- `src/main/java/nu/kson/portfolio/domain/project/Project.java`
- `src/test/java/nu/kson/portfolio/domain/project/ProjectTest.java`

**Behaviours (one test each):**
- `create` sets id, slug, details and createdAt = updatedAt = now
- `update` replaces details, sets updatedAt, keeps id, slug and createdAt
- null id, slug, details, createdAt or updatedAt throws DomainValidationException with that field name
- updatedAt before createdAt: field `updatedAt`
- `isPubliclyVisible` is true for ACTIVE and IN_PROGRESS, false for ARCHIVED
- `DISPLAY_ORDER`: featured before not featured, then lower sortOrder first, then title ignoring case

---

### [ ] T04: Project ports, exceptions and in-memory test repository
SPEC: section 2.2
**Files:**
- `src/main/java/nu/kson/portfolio/application/project/port/out/ProjectRepository.java`
- `src/main/java/nu/kson/portfolio/application/project/port/in/ProjectQueryUseCase.java`
- `src/main/java/nu/kson/portfolio/application/project/port/in/ProjectAdminUseCase.java`
- `src/main/java/nu/kson/portfolio/application/project/ProjectNotFoundException.java`
- `src/main/java/nu/kson/portfolio/application/project/SlugAlreadyExistsException.java`
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepository.java`
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepositoryTest.java`

**Behaviours (one test each):**
- InMemoryProjectRepository implements ProjectRepository with a `LinkedHashMap<String, Project>` keyed by slug value
- save then findBySlug returns the project; findBySlug on unknown slug returns empty
- save returns the project that was passed in, both for a new and an existing slug (do NOT return the result of `Map.put`)
- existsBySlug is true after save and false after deleteBySlug
- saving a project with the same slug again replaces it (findAll size stays 1)
- ProjectNotFoundException message is `Project not found: kson-rental` and getSlug returns the slug
- SlugAlreadyExistsException message is `Slug already exists: kson-rental`

---

### [ ] T05: ProjectService queries
SPEC: section 2.2
**Files:**
- `src/main/java/nu/kson/portfolio/application/project/ProjectService.java`
- `src/test/java/nu/kson/portfolio/application/project/ProjectServiceQueryTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepository.java`

ProjectService implements ONLY ProjectQueryUseCase in this task. Constructor `(ProjectRepository, Clock, Supplier<UUID>)`.
**Behaviours (one test each):**
- listPublicProjects returns empty list for empty repository
- listPublicProjects excludes ARCHIVED projects
- listPublicProjects is sorted by `Project.DISPLAY_ORDER`
- getPublicProject returns the project
- getPublicProject on unknown slug throws ProjectNotFoundException
- getPublicProject on an ARCHIVED project throws ProjectNotFoundException

---

### [ ] T06: ProjectService admin operations
SPEC: section 2.2
**Files:**
- `src/main/java/nu/kson/portfolio/application/project/ProjectService.java`
- `src/test/java/nu/kson/portfolio/application/project/ProjectServiceAdminTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepository.java`
- `src/test/java/nu/kson/portfolio/application/project/ProjectServiceQueryTest.java`

ProjectService now implements BOTH ProjectQueryUseCase and ProjectAdminUseCase. Keep the query methods unchanged.
**Behaviours (one test each):**
- createProject uses the id from the supplier and the clock time for createdAt and updatedAt, and saves it
- createProject with an existing slug throws SlugAlreadyExistsException and does not change the repository
- updateProject replaces details, keeps createdAt, sets updatedAt to the clock time (use a second service with a later Clock.fixed sharing the same repository)
- updateProject on unknown slug throws ProjectNotFoundException
- deleteProject removes the project
- deleteProject on unknown slug throws ProjectNotFoundException
- listAllProjects includes ARCHIVED projects and is sorted by DISPLAY_ORDER. Use exactly this data: `alpha` (ACTIVE, featured false, sortOrder 2), `beta` (ARCHIVED, featured false, sortOrder 0), `gamma` (ACTIVE, featured true, sortOrder 9). Expected order: `gamma`, `beta`, `alpha` (featured first, then lower sortOrder; status does not affect order)

---

### [ ] T07: Flyway migration, JPA entity and Spring Data repository
SPEC: section 2.3
**Files:**
- `src/main/resources/db/migration/V1__create_project_table.sql`
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectJpaEntity.java`
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectJpaRepository.java`

**Behaviours:**
- copy the SQL from SPEC 2.3 exactly
- the existing context test starts, Flyway runs and Hibernate `ddl-auto: validate` accepts the entity (no new test needed in this task)

---

### [ ] T08: Entity mapper
SPEC: section 2.3
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectEntityMapper.java`
- `src/test/java/nu/kson/portfolio/adapter/out/persistence/ProjectEntityMapperTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectJpaEntity.java`

**Behaviours (one test each, plain unit tests, no Spring):**
- domain to entity to domain gives an equal Project
- null repoUrl and demoUrl stay null both ways
- techStack keeps its order
- status is mapped to the same enum value

---

### [ ] T09: Persistence adapter with Testcontainers
SPEC: section 2.3
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectPersistenceAdapter.java`
- `src/test/java/nu/kson/portfolio/adapter/out/persistence/ProjectPersistenceAdapterTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/TestcontainersConfiguration.java`
- `src/main/java/nu/kson/portfolio/adapter/out/persistence/ProjectEntityMapper.java`

`ProjectEntityMapper` has STATIC methods: call `ProjectEntityMapper.toEntity(...)` and `ProjectEntityMapper.toDomain(...)` directly. Do NOT inject the mapper; the adapter constructor takes only `ProjectJpaRepository`.
Start the test class EXACTLY like this (copy it, then add the test methods):
```java
package nu.kson.portfolio.adapter.out.persistence;

import nu.kson.portfolio.TestcontainersConfiguration;
import nu.kson.portfolio.application.project.port.out.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ProjectPersistenceAdapterTest {

    private final ProjectRepository projectRepository;
    private final ProjectJpaRepository projectJpaRepository;

    @Autowired
    ProjectPersistenceAdapterTest(ProjectRepository projectRepository, ProjectJpaRepository projectJpaRepository) {
        this.projectRepository = projectRepository;
        this.projectJpaRepository = projectJpaRepository;
    }
```
Then add a `@BeforeEach` method that calls `projectJpaRepository.deleteAll()`. Use whole-second Instants (Postgres stores microseconds).
**Behaviours (one test each):**
- save then findBySlug returns an equal Project
- findBySlug on unknown slug returns empty
- saving again with the same id updates the row (findAll size 1, new title)
- existsBySlug true after save, false after deleteBySlug
- techStack with 3 items survives the round trip
- findAll returns all saved projects

---

### [ ] T10: Homelab domain
SPEC: section 3.1
**Files:**
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabStatus.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabSummary.java`
- `src/test/java/nu/kson/portfolio/domain/homelab/HomelabDomainTest.java`

**Behaviours (one test each):**
- SensorReading: blank entityId (field `entityId`), blank label (field `label`); null value becomes `unknown`; null unit becomes `""`
- ClusterStatus: negative numbers rejected; nodesReady 3 with nodesTotal 2 rejected (field `nodesReady`); cpu 100.5 rejected (field `cpuUsagePercent`)
- HomelabSummary: null sensors becomes empty list; sensors list is unmodifiable; cluster may be null
- `HomelabSummary.offline(now)` is OFFLINE, empty, null cluster, fetchedAt now, stale false
- `asStale()` keeps sensors, cluster and fetchedAt, sets OFFLINE and stale true

---

### [ ] T11: Homelab ports and MutableClock test helper
SPEC: section 3.2
**Files:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SensorReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/ClusterStatusReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SourceUnavailableException.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/in/GetHomelabSummaryUseCase.java`
- `src/test/java/nu/kson/portfolio/support/MutableClock.java`
- `src/test/java/nu/kson/portfolio/support/MutableClockTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabSummary.java`

`MutableClock extends java.time.Clock`: constructor `(Instant start)`, zone UTC, methods `advance(Duration)` and `set(Instant)`, implements `instant()`, `getZone()`, `withZone(ZoneId)`.
**Behaviours (one test each):**
- instant() returns the start instant
- advance(30 seconds) moves instant() 30 seconds forward
- set(...) replaces the current instant
- SourceUnavailableException keeps message and cause

---

### [ ] T12: HomelabSummaryService, fetching and caching
SPEC: section 3.2
**Files:**
- `src/main/java/nu/kson/portfolio/application/homelab/HomelabSummaryService.java`
- `src/test/java/nu/kson/portfolio/application/homelab/HomelabSummaryServiceTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SensorReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/ClusterStatusReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/in/GetHomelabSummaryUseCase.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabSummary.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabStatus.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`
- `src/test/java/nu/kson/portfolio/support/MutableClock.java`

Use simple fake readers written inside the test class that count calls and can be switched to throw. cacheTtl = 30 seconds.
**Behaviours (one test each):**
- both readers ok: ONLINE, sensors and cluster present, fetchedAt = clock time, stale false
- sensor reader throws: DEGRADED, empty sensors, cluster present
- cluster reader throws: DEGRADED, sensors present, cluster null
- both throw and nothing earlier: equals `HomelabSummary.offline(now)`
- an IllegalStateException from a reader also counts as failure
- second call within 29 seconds returns the cached summary and readers are called once
- call after 30 seconds calls the readers again

Facit for the cache tests: clock starts at `2026-01-01T10:00:00Z`. Call 1 at 10:00:00 calls each reader once. Advance 29 s, call 2 returns the SAME object (`isSameAs`), each reader still called once. Advance 1 s more (10:00:30, age exactly 30 s), call 3 calls each reader again (twice in total).
- a failed (OFFLINE) result is also cached for 30 seconds

---

### [ ] T13: HomelabSummaryService, stale fallback
SPEC: section 3.2 (rule "both fail and an earlier ONLINE/DEGRADED summary exists")
**Files:**
- `src/main/java/nu/kson/portfolio/application/homelab/HomelabSummaryService.java`
- `src/test/java/nu/kson/portfolio/application/homelab/HomelabSummaryServiceFallbackTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SensorReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/ClusterStatusReader.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabSummary.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`
- `src/test/java/nu/kson/portfolio/support/MutableClock.java`
- `src/test/java/nu/kson/portfolio/application/homelab/HomelabSummaryServiceTest.java`

Do not break the T12 tests.
**Behaviours (one test each):**
- success, then 31 seconds later both fail: returns previous sensors and cluster, status OFFLINE, stale true, fetchedAt from the successful fetch
  Facit: success at `2026-01-01T10:00:00Z` (fetchedAt 10:00:00). Advance 31 s, make both readers throw, call: OFFLINE, stale true, fetchedAt still 10:00:00, same sensors and cluster as before.
- the stale result is cached for 30 seconds
- after the sources recover (31 more seconds): ONLINE, stale false, new fetchedAt
- a DEGRADED summary also counts as earlier success

---

### [ ] T14: Home Assistant adapter
SPEC: section 3.3
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/out/homeassistant/HomeAssistantProperties.java`
- `src/main/java/nu/kson/portfolio/adapter/out/homeassistant/HaStateResponse.java`
- `src/main/java/nu/kson/portfolio/adapter/out/homeassistant/HomeAssistantSensorReader.java`
- `src/test/java/nu/kson/portfolio/adapter/out/homeassistant/HomeAssistantSensorReaderTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SensorReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SourceUnavailableException.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`

Test: plain JUnit (no Spring). Properties: baseUrl `baseUrl()`, token `test-token`, timeout 500 ms.
Start the test class EXACTLY like this (copy it, then add the test methods):
```java
package nu.kson.portfolio.adapter.out.homeassistant;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HomeAssistantSensorReaderTest {

    private WireMockServer wireMock;

    @BeforeEach
    void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
    }

    @AfterEach
    void stopWireMock() {
        wireMock.stop();
    }

    private URI baseUrl() {
        return URI.create("http://localhost:" + wireMock.port());
    }
```
Stub with `wireMock.stubFor(...)` and verify with `wireMock.verify(...)` (use the instance, not the static `stubFor`).
**Behaviours (one test each):**
- maps state and unit_of_measurement, label comes from config
- sends header `Authorization: Bearer test-token` (verify with WireMock)
- missing unit_of_measurement gives unit `""`
- 404 for one sensor skips it, the others are returned in config order
- 500 throws SourceUnavailableException
- response delayed 2000 ms throws SourceUnavailableException
- no configured sensors returns empty list and makes no requests

---

### [ ] T15: Prometheus adapter
SPEC: section 3.4
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/out/prometheus/PrometheusProperties.java`
- `src/main/java/nu/kson/portfolio/adapter/out/prometheus/PrometheusQueryResponse.java`
- `src/main/java/nu/kson/portfolio/adapter/out/prometheus/PrometheusClusterStatusReader.java`
- `src/test/java/nu/kson/portfolio/adapter/out/prometheus/PrometheusClusterStatusReaderTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/ClusterStatusReader.java`
- `src/main/java/nu/kson/portfolio/application/homelab/port/out/SourceUnavailableException.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`

Plain JUnit (no Spring). Stub with `get(urlPathEqualTo("/api/v1/query")).withQueryParam("query", equalTo(...))` and `okJson(...)`.
Start the test class EXACTLY like this (copy it, then add the test methods):
```java
package nu.kson.portfolio.adapter.out.prometheus;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrometheusClusterStatusReaderTest {

    private WireMockServer wireMock;

    @BeforeEach
    void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
    }

    @AfterEach
    void stopWireMock() {
        wireMock.stop();
    }

    private URI baseUrl() {
        return URI.create("http://localhost:" + wireMock.port());
    }
```
Stub with `wireMock.stubFor(...)` and verify with `wireMock.verify(...)` (use the instance, not the static `stubFor`).
Example body:
`{"status":"success","data":{"resultType":"vector","result":[{"metric":{},"value":[1767261600,"2"]}]}}`
**Behaviours (one test each):**
- maps all four queries to ClusterStatus (2 ready, 2 total, 17 pods, cpu 23.4)
- a query containing braces and quotes, `count(up{job="node"})`, is sent correctly
- empty result list gives 0 for that value
- cpu 130 is clamped to 100; nodesReady larger than nodesTotal is clamped to nodesTotal
  Facit: cpu value `"130"` gives `cpuUsagePercent` 100.0. nodesReady `"3"` with nodesTotal `"2"` gives nodesReady 2 and nodesTotal 2.
- `"status":"error"` throws SourceUnavailableException
- HTTP 503 throws SourceUnavailableException
- response delayed 2000 ms throws SourceUnavailableException

---

### [ ] T16: Spring wiring
SPEC: section 3.5
**Files:**
- `src/main/java/nu/kson/portfolio/config/HomelabProperties.java`
- `src/main/java/nu/kson/portfolio/config/ApplicationConfig.java`

**Given tests:**
- `src/test/java/nu/kson/portfolio/config/ApplicationConfigTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/TestcontainersConfiguration.java`

`@ConfigurationPropertiesScan` is already on PortfolioApiApplication (added during setup).
The test class is given (see **Given tests:**). Do not create or change it.
**Behaviours (one test each):**
- a ProjectQueryUseCase bean and a ProjectAdminUseCase bean exist
- a GetHomelabSummaryUseCase bean exists
- the Clock bean uses zone UTC
- HomelabProperties cacheTtl is 30 seconds (from application.yaml)

---

### [ ] T17: Web DTOs and mapper
SPEC: section 4 (DTOs)
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectResponse.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectRequest.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectWebMapper.java`
- `src/test/java/nu/kson/portfolio/adapter/in/web/ProjectWebMapperTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/domain/project/Project.java`
- `src/main/java/nu/kson/portfolio/domain/project/ProjectDetails.java`
- `src/main/java/nu/kson/portfolio/domain/project/ProjectStatus.java`
- `src/main/java/nu/kson/portfolio/domain/project/Slug.java`
- `src/main/java/nu/kson/portfolio/domain/DomainValidationException.java`

**Behaviours (one test each, plain unit tests):**
- toResponse copies all fields, urls as strings, status as name, no id
- toDetails maps a full request
- featured null becomes false, sortOrder null becomes 0
- blank repoUrl becomes null
- status `active` (lowercase) or null throws DomainValidationException with field `status`
- repoUrl `ht tp://bad url` throws DomainValidationException with field `repoUrl`

---

### [ ] T18: Exception handler and public project controller
SPEC: section 4 (errors, endpoints)
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/in/web/ApiExceptionHandler.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectController.java`
- `src/test/java/nu/kson/portfolio/adapter/in/web/ProjectControllerTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/project/port/in/ProjectQueryUseCase.java`
- `src/main/java/nu/kson/portfolio/application/project/ProjectService.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectResponse.java`
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepository.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectWebMapper.java`

ProjectController depends on `ProjectQueryUseCase`. Test: real ProjectService with InMemoryProjectRepository and Clock.fixed, `MockMvcBuilders.standaloneSetup(new ProjectController(service)).setControllerAdvice(new ApiExceptionHandler()).build()`.
**Behaviours (one test each):**
- GET /api/projects returns 200 and public projects in display order (`$[0].slug`, `$[1].slug`)
- GET /api/projects does not include archived projects
- GET /api/projects/kson-rental returns 200 with `$.title`
- GET /api/projects/unknown-slug returns 404 with `$.title` = `Not found`
- GET /api/projects/Bad_Slug returns 400 with `$.field` = `slug`

---

### [ ] T19: Admin project controller
SPEC: section 4 (endpoints)
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/in/web/AdminProjectController.java`
- `src/test/java/nu/kson/portfolio/adapter/in/web/AdminProjectControllerTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/project/port/in/ProjectAdminUseCase.java`
- `src/main/java/nu/kson/portfolio/application/project/ProjectService.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectRequest.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectResponse.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ProjectWebMapper.java`
- `src/test/java/nu/kson/portfolio/support/InMemoryProjectRepository.java`
- `src/test/java/nu/kson/portfolio/adapter/in/web/ProjectControllerTest.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/ApiExceptionHandler.java`

AdminProjectController depends on `ProjectAdminUseCase`. Same test setup as T18. Request bodies as text blocks.
**Behaviours (one test each):**
- GET /api/admin/projects includes archived projects
- POST valid body returns 201, header `Location` = `/api/projects/<slug>`, body `$.slug`
- POST with blank title returns 400 with `$.field` = `title`
- POST with existing slug returns 409
- PUT /api/admin/projects/kson-rental returns 200 with the new title
- PUT on unknown slug returns 404
- DELETE returns 204, a second DELETE returns 404

---

### [ ] T20: Homelab endpoint
SPEC: section 4 (HomelabSummaryResponse)
**Files:**
- `src/main/java/nu/kson/portfolio/adapter/in/web/HomelabSummaryResponse.java`
- `src/main/java/nu/kson/portfolio/adapter/in/web/HomelabController.java`
- `src/test/java/nu/kson/portfolio/adapter/in/web/HomelabControllerTest.java`

**Read:**
- `src/main/java/nu/kson/portfolio/application/homelab/port/in/GetHomelabSummaryUseCase.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabSummary.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/SensorReading.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/ClusterStatus.java`
- `src/main/java/nu/kson/portfolio/domain/homelab/HomelabStatus.java`

Test: standalone MockMvc, the use case is a lambda returning a fixed HomelabSummary.
**Behaviours (one test each):**
- GET /api/homelab/summary returns 200 with status, stale, sensors[0].label, value, unit and cluster.nodesReady
- the response never contains entityId (`$.sensors[0].entityId` does not exist)
- cluster is null in JSON when the summary has no cluster
- response header `Cache-Control` contains `max-age=30`

---

### [ ] T21: CORS
SPEC: section 4 (CORS)
**Files:**
- `src/main/java/nu/kson/portfolio/config/CorsProperties.java`
- `src/main/java/nu/kson/portfolio/config/WebConfig.java`

**Given tests:**
- `src/test/java/nu/kson/portfolio/config/WebConfigTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/config/ApplicationConfigTest.java`

The test class is given (see **Given tests:**). Do not create or change it.
**Behaviours (one test each):**
- preflight OPTIONS /api/projects from `http://localhost:5173` with `Access-Control-Request-Method: GET` returns 200 and `Access-Control-Allow-Origin: http://localhost:5173`
- preflight from `http://evil.example` returns 403

---

### [ ] T22: End-to-end test
SPEC: sections 4 and 5
**Given tests:**
- `src/test/java/nu/kson/portfolio/EndToEndTest.java`

**Read:**
- `src/test/java/nu/kson/portfolio/config/WebConfigTest.java`

The test class is given (see **Given tests:**). Do not create or change it.
**Behaviours (one test each):**
- create via POST, then GET /api/projects contains it, GET /api/projects/{slug} returns it
- update via PUT, then GET shows the new title
- delete via DELETE, then GET /api/projects/{slug} returns 404
- GET /actuator/health returns 200 with `$.status` = `UP`
- GET /actuator/env returns 404
- GET /api/homelab/summary returns 200 with `$.status` = `OFFLINE` (sources unreachable)

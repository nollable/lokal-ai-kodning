# Agent rules (read before every task)

You implement ONE task at a time in a Spring Boot 4 / Java 25 backend built with hexagonal architecture.
The current task is in `.loop/current-task.md`. Domain details are in `SPEC.md`.

## Hard rules

1. Only create or edit the files listed under **Files** in the current task. Never touch any other file (not `pom.xml`, not `application.yaml`, not tests from earlier tasks).
2. Never delete, weaken or skip tests. Never use `@Disabled`.
3. Do not add dependencies. Use only what is already in `pom.xml`.
4. No Lombok. Use Java records for value objects, DTOs and responses.
5. Constructor injection only. No field injection, no `@Autowired` on fields. When the task gives a test class header, copy it exactly.
6. Code, comments and identifiers in English.
7. Implement exactly the behaviours listed in the task. Do not add extra features.
9. Some files start as skeletons containing `TODO(loop)`. Keep the package, imports, annotations, fields and signatures, and replace every `TODO(loop)` comment and `throw new UnsupportedOperationException("TODO(loop)")` with working code.
10. Files listed under **Given tests** are finished tests. Never change them; make the production code pass them.
8. Always write a file using its full path from the repository root, exactly as listed (e.g. `src/main/java/nu/kson/portfolio/domain/project/Slug.java`). Never use a bare file name.

## Architecture (enforced by `ArchitectureTest`, the build fails if you break it)

```
nu.kson.portfolio
  domain/            plain Java only (java.*). No Spring, Jakarta, Jackson, Hibernate.
  application/       plain Java + domain. No Spring annotations at all.
    <feature>/port/in/    use case interfaces (called by web adapter)
    <feature>/port/out/   interfaces the application needs (implemented by adapters)
  adapter/in/web/        REST controllers and DTOs (Spring allowed)
  adapter/out/<name>/    persistence, homeassistant, prometheus (Spring allowed)
  config/                Spring wiring (@Configuration, @Bean)
```

- Adapters never depend on other adapters.
- Application services are plain classes. They become beans in `config/ApplicationConfig.java`.
- `@RestController` only in `adapter.in.web`. `@Entity` only in `adapter.out.persistence`.

## Spring Boot 4 rules (your training data is mostly Spring Boot 3: follow these exactly)

- Do NOT use `@WebMvcTest`, `@DataJpaTest`, `@AutoConfigureMockMvc` or `@MockBean`.
- Controller unit tests: `MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build()`.
- Integration tests: `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`, and build MockMvc with `MockMvcBuilders.webAppContextSetup(context).build()`.
- `TestcontainersConfiguration` is `nu.kson.portfolio.TestcontainersConfiguration`. Import it, never write your own container setup.
- Do NOT use `ObjectMapper` or any Jackson annotation. Write JSON in tests as Java text blocks. Assert responses with `jsonPath(...)`.
- HTTP client: `org.springframework.web.client.RestClient`.
- WireMock: `com.github.tomakehurst.wiremock.WireMockServer`, `WireMockConfiguration.options().dynamicPort()`, static import `com.github.tomakehurst.wiremock.client.WireMock.*`.

## Test style

- JUnit 5 + AssertJ (`assertThat`, `assertThatThrownBy`).
- One behaviour per test method. Descriptive names, e.g. `rejectsUppercaseSlug()`.
- Fixed time only: `Instant.parse("2026-01-01T10:00:00Z")`, `Clock.fixed(...)`. Never `Instant.now()` in tests.
- Shared test helpers live in `src/test/java/nu/kson/portfolio/support/`.

## When unsure

Write the simplest code that satisfies the listed behaviours. Re-read the SPEC.md section the task points to.

package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.application.project.ProjectService;
import nu.kson.portfolio.domain.project.Project;
import nu.kson.portfolio.domain.project.ProjectDetails;
import nu.kson.portfolio.domain.project.ProjectStatus;
import nu.kson.portfolio.domain.project.Slug;
import nu.kson.portfolio.support.InMemoryProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminProjectControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private InMemoryProjectRepository repository;
    private MockMvc mockMvc;

    private void givenProject(String slug, String title, ProjectStatus status, boolean featured, int sortOrder) {
        repository.save(Project.create(UUID.randomUUID(), Slug.of(slug),
                new ProjectDetails(title, "Summary", "", List.of("Java"), null, null, status, featured, sortOrder), NOW));
    }

    private static final String BODY = """
            {"slug":"kson-rental","title":"Kson Rental","summary":"Car rental demo","description":"",
             "techStack":["Java"],"repoUrl":null,"demoUrl":null,"status":"ACTIVE","featured":false,"sortOrder":0}
            """;

    @BeforeEach
    void setUp() {
        repository = new InMemoryProjectRepository();
        ProjectService service = new ProjectService(repository, Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminProjectController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    // Requests: post("/api/admin/projects").contentType(MediaType.APPLICATION_JSON).content(BODY)

    @Test
    void listIncludesArchivedProjects() {
        // TODO(loop): givenProject("old", "Old", ARCHIVED, false, 0): GET /api/admin/projects 200, $[0].slug "old"
    }

    @Test
    void postCreatesProjectWithLocation() {
        // TODO(loop): POST BODY: 201, header Location "/api/projects/kson-rental", $.slug "kson-rental"
    }

    @Test
    void postWithBlankTitleReturns400() {
        // TODO(loop): BODY.replace("\"Kson Rental\"", "\"  \""): 400, content contains "\"field\":\"title\""
    }

    @Test
    void postWithExistingSlugReturns409() {
        // TODO(loop): givenProject("kson-rental", ...), POST BODY: 409
    }

    @Test
    void putUpdatesTitle() {
        // TODO(loop): givenProject("kson-rental", "Old title", ACTIVE, false, 0), PUT /api/admin/projects/kson-rental with BODY: 200, $.title "Kson Rental"
    }

    @Test
    void putUnknownSlugReturns404() {
        // TODO(loop): PUT /api/admin/projects/unknown-slug with BODY: 404
    }

    @Test
    void deleteReturns204ThenSecondDeleteReturns404() {
        // TODO(loop): givenProject("kson-rental", ...), DELETE twice: 204, then 404
    }
}

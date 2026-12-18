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

class ProjectControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private InMemoryProjectRepository repository;
    private MockMvc mockMvc;

    private void givenProject(String slug, String title, ProjectStatus status, boolean featured, int sortOrder) {
        repository.save(Project.create(UUID.randomUUID(), Slug.of(slug),
                new ProjectDetails(title, "Summary", "", List.of("Java"), null, null, status, featured, sortOrder), NOW));
    }

    @BeforeEach
    void setUp() {
        repository = new InMemoryProjectRepository();
        ProjectService service = new ProjectService(repository, Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID);
        mockMvc = MockMvcBuilders.standaloneSetup(new ProjectController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    // Problem details: assert the field with content().string(containsString("\"field\":\"slug\""))

    @Test
    void listReturnsPublicProjectsInDisplayOrder() {
        // TODO(loop): givenProject("alpha", "Alpha", ACTIVE, false, 2), givenProject("gamma", "Gamma", ACTIVE, true, 9): GET /api/projects 200, $[0].slug "gamma", $[1].slug "alpha" (mockMvc.perform(...).andExpect(...))
    }

    @Test
    void listExcludesArchivedProjects() {
        // TODO(loop): givenProject("old", "Old", ARCHIVED, false, 0): GET /api/projects returns $.length() 0
    }

    @Test
    void getReturnsTheProject() {
        // TODO(loop): givenProject("kson-rental", "Kson Rental", ACTIVE, false, 0): GET /api/projects/kson-rental 200, $.title "Kson Rental"
    }

    @Test
    void getUnknownSlugReturns404() {
        // TODO(loop): GET /api/projects/unknown-slug: 404, $.title "Not found"
    }

    @Test
    void getInvalidSlugReturns400() {
        // TODO(loop): GET /api/projects/Bad_Slug: 400, content contains "\"field\":\"slug\""
    }
}

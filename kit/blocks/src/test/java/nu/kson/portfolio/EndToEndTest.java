package nu.kson.portfolio;

import nu.kson.portfolio.adapter.out.persistence.ProjectJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "homelab.home-assistant.base-url=http://localhost:1",
        "homelab.prometheus.base-url=http://localhost:1"})
@Import(TestcontainersConfiguration.class)
class EndToEndTest {

    private static final String BODY = """
            {"slug":"e2e-project","title":"E2E","summary":"End to end","description":"",
             "techStack":["Java"],"repoUrl":null,"demoUrl":null,"status":"ACTIVE","featured":false,"sortOrder":0}
            """;

    private final MockMvc mockMvc;
    private final ProjectJpaRepository projectJpaRepository;

    @Autowired
    EndToEndTest(WebApplicationContext context, ProjectJpaRepository projectJpaRepository) {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        this.projectJpaRepository = projectJpaRepository;
    }

    @BeforeEach
    void cleanDatabase() {
        projectJpaRepository.deleteAll();
    }

    private void createProject() throws Exception {
        mockMvc.perform(post("/api/admin/projects").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void createdProjectIsListedAndReadable() throws Exception {
        createProject();
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("e2e-project"));
        mockMvc.perform(get("/api/projects/e2e-project"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("E2E"));
    }

    @Test
    void updatedTitleIsVisible() throws Exception {
        createProject();
        mockMvc.perform(put("/api/admin/projects/e2e-project").contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"E2E\"", "\"Updated\"")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/e2e-project"))
                .andExpect(jsonPath("$.title").value("Updated"));
    }

    @Test
    void deletedProjectIsGone() throws Exception {
        createProject();
        mockMvc.perform(delete("/api/admin/projects/e2e-project")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/e2e-project")).andExpect(status().isNotFound());
    }

    @Test
    void healthIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void envEndpointIsNotExposed() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }

    @Test
    void homelabSummaryIsOfflineWhenSourcesAreUnreachable() throws Exception {
        mockMvc.perform(get("/api/homelab/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFLINE"));
    }
}

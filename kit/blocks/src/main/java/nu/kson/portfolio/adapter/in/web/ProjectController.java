package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.application.project.port.in.ProjectQueryUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectQueryUseCase projects;

    public ProjectController(ProjectQueryUseCase projects) {
        this.projects = projects;
    }

    @GetMapping
    public List<ProjectResponse> list() {
        // TODO(loop): projects.listPublicProjects() mapped with ProjectWebMapper::toResponse
        throw new UnsupportedOperationException("TODO(loop)");
    }

    @GetMapping("/{slug}")
    public ProjectResponse get(@PathVariable("slug") String slug) {
        // TODO(loop): ProjectWebMapper.toResponse(projects.getPublicProject(ProjectWebMapper.toSlug(slug)))
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.application.project.port.in.ProjectAdminUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/admin/projects")
public class AdminProjectController {

    private final ProjectAdminUseCase projects;

    public AdminProjectController(ProjectAdminUseCase projects) {
        this.projects = projects;
    }

    @GetMapping
    public List<ProjectResponse> list() {
        // TODO(loop): projects.listAllProjects() mapped with ProjectWebMapper::toResponse
        throw new UnsupportedOperationException("TODO(loop)");
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(@RequestBody ProjectRequest request) {
        // TODO(loop): create with ProjectWebMapper.toSlug(request.slug()) and ProjectWebMapper.toDetails(request);
        // return ResponseEntity.created(URI.create("/api/projects/" + slug)).body(response)
        throw new UnsupportedOperationException("TODO(loop)");
    }

    @PutMapping("/{slug}")
    public ProjectResponse update(@PathVariable("slug") String slug, @RequestBody ProjectRequest request) {
        // TODO(loop): projects.updateProject(toSlug(slug), toDetails(request)); the slug in the body is ignored
        throw new UnsupportedOperationException("TODO(loop)");
    }

    @DeleteMapping("/{slug}")
    public ResponseEntity<Void> delete(@PathVariable("slug") String slug) {
        // TODO(loop): projects.deleteProject(toSlug(slug)); return ResponseEntity.noContent().build()
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

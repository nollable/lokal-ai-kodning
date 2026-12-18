package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.domain.DomainValidationException;
import nu.kson.portfolio.domain.project.Project;
import nu.kson.portfolio.domain.project.ProjectDetails;
import nu.kson.portfolio.domain.project.ProjectStatus;
import nu.kson.portfolio.domain.project.Slug;

import java.net.URI;

public final class ProjectWebMapper {

    private ProjectWebMapper() {
    }

    public static ProjectResponse toResponse(Project project) {
        // TODO(loop): copy all fields from project.slug() and project.details(); urls with toString() (null stays null);
        // status with name(); createdAt and updatedAt from project. Never expose the id.
        throw new UnsupportedOperationException("TODO(loop)");
    }

    public static Slug toSlug(String value) {
        return Slug.of(value);
    }

    public static ProjectDetails toDetails(ProjectRequest request) {
        // TODO(loop): new ProjectDetails(title, summary, description, techStack, toUrl(repoUrl, "repoUrl"),
        //   toUrl(demoUrl, "demoUrl"), toStatus(status), featured == null ? false : featured, sortOrder == null ? 0 : sortOrder)
        throw new UnsupportedOperationException("TODO(loop)");
    }

    private static URI toUrl(String value, String field) {
        // TODO(loop): null or blank -> null; otherwise URI.create(value);
        // catch IllegalArgumentException -> throw new DomainValidationException(field, "Invalid URL: " + value)
        throw new UnsupportedOperationException("TODO(loop)");
    }

    private static ProjectStatus toStatus(String value) {
        // TODO(loop): null -> DomainValidationException("status", ...); otherwise ProjectStatus.valueOf(value) (exact, case-sensitive);
        // catch IllegalArgumentException -> DomainValidationException("status", ...)
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.domain.DomainValidationException;
import nu.kson.portfolio.domain.project.Project;
import nu.kson.portfolio.domain.project.ProjectDetails;
import nu.kson.portfolio.domain.project.ProjectStatus;
import nu.kson.portfolio.domain.project.Slug;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectWebMapperTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private static ProjectRequest request(String repoUrl, String status, Boolean featured, Integer sortOrder) {
        return new ProjectRequest("kson-rental", "Kson Rental", "Car rental demo", "Longer text", List.of("Java", "Spring"),
                repoUrl, null, status, featured, sortOrder);
    }

    @Test
    void toResponseCopiesAllFields() {
        // TODO(loop): Project.create(UUID.randomUUID(), Slug.of("kson-rental"), details with repoUrl https://github.com/nollable/x, NOW): response.slug "kson-rental", repoUrl "https://github.com/nollable/x", status "ACTIVE", createdAt NOW
    }

    @Test
    void toDetailsMapsAFullRequest() {
        // TODO(loop): request("https://github.com/nollable/x", "IN_PROGRESS", true, 3): title "Kson Rental", repoUrl URI, status IN_PROGRESS, featured true, sortOrder 3
    }

    @Test
    void nullFeaturedAndSortOrderGetDefaults() {
        // TODO(loop): request(null, "ACTIVE", null, null): featured false, sortOrder 0
    }

    @Test
    void blankRepoUrlBecomesNull() {
        // TODO(loop): request("  ", "ACTIVE", null, null): repoUrl null
    }

    @Test
    void invalidStatusThrowsWithFieldStatus() {
        // TODO(loop): "active" and null both throw DomainValidationException with getField() "status"
    }

    @Test
    void invalidUrlThrowsWithFieldRepoUrl() {
        // TODO(loop): request("ht tp://bad url", "ACTIVE", null, null): DomainValidationException with getField() "repoUrl"
    }
}

package nu.kson.portfolio.adapter.in.web;

import java.time.Instant;
import java.util.List;

public record ProjectResponse(String slug, String title, String summary, String description, List<String> techStack,
                              String repoUrl, String demoUrl, String status, boolean featured, int sortOrder,
                              Instant createdAt, Instant updatedAt) {
}

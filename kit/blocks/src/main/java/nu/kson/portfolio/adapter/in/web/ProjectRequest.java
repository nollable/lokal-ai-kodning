package nu.kson.portfolio.adapter.in.web;

import java.util.List;

public record ProjectRequest(String slug, String title, String summary, String description, List<String> techStack,
                             String repoUrl, String demoUrl, String status, Boolean featured, Integer sortOrder) {
}

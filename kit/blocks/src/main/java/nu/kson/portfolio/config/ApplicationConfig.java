package nu.kson.portfolio.config;

import nu.kson.portfolio.application.homelab.HomelabSummaryService;
import nu.kson.portfolio.application.homelab.port.out.ClusterStatusReader;
import nu.kson.portfolio.application.homelab.port.out.SensorReader;
import nu.kson.portfolio.application.project.ProjectService;
import nu.kson.portfolio.application.project.port.out.ProjectRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.UUID;

@Configuration
public class ApplicationConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public ProjectService projectService(ProjectRepository repository, Clock clock) {
        return new ProjectService(repository, clock, UUID::randomUUID);
    }

    @Bean
    public HomelabSummaryService homelabSummaryService(SensorReader sensors, ClusterStatusReader cluster,
                                                       Clock clock, HomelabProperties properties) {
        return new HomelabSummaryService(sensors, cluster, clock, properties.cacheTtl());
    }
}

package nu.kson.portfolio.config;

import nu.kson.portfolio.TestcontainersConfiguration;
import nu.kson.portfolio.application.homelab.port.in.GetHomelabSummaryUseCase;
import nu.kson.portfolio.application.project.port.in.ProjectAdminUseCase;
import nu.kson.portfolio.application.project.port.in.ProjectQueryUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ApplicationConfigTest {

    private final ApplicationContext context;

    @Autowired
    ApplicationConfigTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void projectUseCaseBeansExist() {
        assertThat(context.getBean(ProjectQueryUseCase.class)).isNotNull();
        assertThat(context.getBean(ProjectAdminUseCase.class)).isNotNull();
    }

    @Test
    void homelabUseCaseBeanExists() {
        assertThat(context.getBean(GetHomelabSummaryUseCase.class)).isNotNull();
    }

    @Test
    void clockUsesUtc() {
        assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);
    }

    @Test
    void cacheTtlIsThirtySeconds() {
        assertThat(context.getBean(HomelabProperties.class).cacheTtl()).isEqualTo(Duration.ofSeconds(30));
    }
}

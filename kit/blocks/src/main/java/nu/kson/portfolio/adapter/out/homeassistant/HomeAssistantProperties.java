package nu.kson.portfolio.adapter.out.homeassistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.List;

@ConfigurationProperties("homelab.home-assistant")
public record HomeAssistantProperties(URI baseUrl, String token, Duration timeout, List<Sensor> sensors) {

    public HomeAssistantProperties {
        timeout = timeout == null ? Duration.ofSeconds(2) : timeout;
        sensors = sensors == null ? List.of() : List.copyOf(sensors);
    }

    public record Sensor(String entityId, String label) {
    }
}

package nu.kson.portfolio.adapter.out.prometheus;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties("homelab.prometheus")
public record PrometheusProperties(URI baseUrl, Duration timeout, Queries queries) {

    public PrometheusProperties {
        timeout = timeout == null ? Duration.ofSeconds(2) : timeout;
    }

    public record Queries(String nodesReady, String nodesTotal, String podsRunning, String cpuUsagePercent) {
    }
}

package nu.kson.portfolio.adapter.out.prometheus;

import nu.kson.portfolio.application.homelab.port.out.ClusterStatusReader;
import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import nu.kson.portfolio.domain.homelab.ClusterStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PrometheusClusterStatusReader implements ClusterStatusReader {

    private final PrometheusProperties properties;
    private final RestClient restClient;

    public PrometheusClusterStatusReader(PrometheusProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        this.restClient = RestClient.builder()
                .baseUrl(String.valueOf(properties.baseUrl()))
                .requestFactory(factory)
                .build();
    }

    @Override
    public ClusterStatus readClusterStatus() {
        // TODO(loop): implement SPEC 3.4 using query(...) for the four queries in properties.queries().
        // ints with (int) Math.round(...); cpu clamped to 0..100; nodesReady clamped to at most nodesTotal.
        throw new UnsupportedOperationException("TODO(loop)");
    }

    private double query(String promQl) {
        // TODO(loop): restClient.get().uri("/api/v1/query?query={q}", promQl).retrieve().body(PrometheusQueryResponse.class)
        // status not "success" -> SourceUnavailableException; empty result list -> 0;
        // otherwise Double.parseDouble(String.valueOf(result.get(0).value().get(1))).
        // RestClientException or NumberFormatException -> SourceUnavailableException.
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

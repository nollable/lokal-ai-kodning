package nu.kson.portfolio.adapter.out.prometheus;

import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import nu.kson.portfolio.domain.homelab.ClusterStatus;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrometheusClusterStatusReaderTest {

    private WireMockServer wireMock;

    @BeforeEach
    void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
    }

    @AfterEach
    void stopWireMock() {
        wireMock.stop();
    }

    private URI baseUrl() {
        return URI.create("http://localhost:" + wireMock.port());
    }

    private PrometheusClusterStatusReader reader(String nodesReady, String nodesTotal, String pods, String cpu) {
        return new PrometheusClusterStatusReader(new PrometheusProperties(baseUrl(), Duration.ofMillis(500),
                new PrometheusProperties.Queries(nodesReady, nodesTotal, pods, cpu)));
    }

    private void stubQuery(String query, String value) {
        wireMock.stubFor(get(urlPathEqualTo("/api/v1/query")).withQueryParam("query", equalTo(query))
                .willReturn(okJson("{\"status\":\"success\",\"data\":{\"resultType\":\"vector\",\"result\":[{\"metric\":{},\"value\":[1767261600,\"" + value + "\"]}]}}")));
    }

    private void stubEmpty(String query) {
        wireMock.stubFor(get(urlPathEqualTo("/api/v1/query")).withQueryParam("query", equalTo(query))
                .willReturn(okJson("{\"status\":\"success\",\"data\":{\"resultType\":\"vector\",\"result\":[]}}")));
    }

    @Test
    void mapsAllFourQueries() {
        // TODO(loop): stubQuery for "ready"="2", "total"="2", "pods"="17", "cpu"="23.4": ClusterStatus(2, 2, 17, 23.4)
    }

    @Test
    void queryWithBracesAndQuotesIsSentCorrectly() {
        // TODO(loop): use query count(up{job="node"}) for nodesTotal with stubQuery: nodesTotal is read correctly
    }

    @Test
    void emptyResultGivesZero() {
        // TODO(loop): stubEmpty for "pods": podsRunning 0
    }

    @Test
    void valuesAreClamped() {
        // TODO(loop): cpu "130" gives 100.0; nodesReady "3" with nodesTotal "2" gives nodesReady 2
    }

    @Test
    void errorStatusThrowsSourceUnavailable() {
        // TODO(loop): okJson("{\"status\":\"error\"}") for a query: SourceUnavailableException
    }

    @Test
    void http503ThrowsSourceUnavailable() {
        // TODO(loop): aResponse().withStatus(503): SourceUnavailableException
    }

    @Test
    void slowResponseThrowsSourceUnavailable() {
        // TODO(loop): stub with .willReturn(okJson(...).withFixedDelay(2000)) (the delay goes on the RESPONSE, not on get(...)): SourceUnavailableException
    }
}

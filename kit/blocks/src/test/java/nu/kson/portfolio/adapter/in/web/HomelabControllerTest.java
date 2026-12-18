package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.domain.homelab.ClusterStatus;
import nu.kson.portfolio.domain.homelab.HomelabStatus;
import nu.kson.portfolio.domain.homelab.HomelabSummary;
import nu.kson.portfolio.domain.homelab.SensorReading;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HomelabControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private static MockMvc mockMvcReturning(HomelabSummary summary) {
        return MockMvcBuilders.standaloneSetup(new HomelabController(() -> summary)).build();
    }

    private static HomelabSummary online() {
        return new HomelabSummary(HomelabStatus.ONLINE,
                List.of(new SensorReading("sensor.office_temperature", "Kontor", "21.5", "C")),
                new ClusterStatus(2, 2, 17, 23.4), NOW, false);
    }

    @Test
    void returnsSummary() {
        // TODO(loop): mockMvcReturning(online()): GET /api/homelab/summary 200, $.status "ONLINE", $.stale false, $.sensors[0].label "Kontor", $.sensors[0].value "21.5", $.sensors[0].unit "C", $.cluster.nodesReady 2
    }

    @Test
    void neverExposesEntityId() {
        // TODO(loop): $.sensors[0].entityId doesNotExist()
    }

    @Test
    void clusterIsNullWhenMissing() {
        // TODO(loop): HomelabSummary.offline(NOW): $.cluster is null (jsonPath("$.cluster").value((Object) null)) or content contains "\"cluster\":null"
    }

    @Test
    void setsCacheControlHeader() {
        // TODO(loop): header().string("Cache-Control", containsString("max-age=30"))
    }
}

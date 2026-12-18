package nu.kson.portfolio.application.homelab;

import nu.kson.portfolio.application.homelab.port.out.ClusterStatusReader;
import nu.kson.portfolio.application.homelab.port.out.SensorReader;
import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import nu.kson.portfolio.domain.homelab.ClusterStatus;
import nu.kson.portfolio.domain.homelab.HomelabStatus;
import nu.kson.portfolio.domain.homelab.HomelabSummary;
import nu.kson.portfolio.domain.homelab.SensorReading;
import nu.kson.portfolio.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HomelabSummaryServiceFallbackTest {

    static final class FakeSensorReader implements SensorReader {
        int calls;
        RuntimeException failure;
        List<SensorReading> readings = List.of(new SensorReading("sensor.office_temperature", "Kontor", "21.5", "C"));

        @Override
        public List<SensorReading> readSensors() {
            calls++;
            if (failure != null) {
                throw failure;
            }
            return readings;
        }
    }

    static final class FakeClusterReader implements ClusterStatusReader {
        int calls;
        RuntimeException failure;
        ClusterStatus status = new ClusterStatus(2, 2, 17, 23.4);

        @Override
        public ClusterStatus readClusterStatus() {
            calls++;
            if (failure != null) {
                throw failure;
            }
            return status;
        }
    }

    private static final Instant START = Instant.parse("2026-01-01T10:00:00Z");

    private FakeSensorReader sensors;
    private FakeClusterReader cluster;
    private MutableClock clock;
    private HomelabSummaryService service;

    @BeforeEach
    void setUp() {
        sensors = new FakeSensorReader();
        cluster = new FakeClusterReader();
        clock = new MutableClock(START);
        service = new HomelabSummaryService(sensors, cluster, clock, Duration.ofSeconds(30));
    }

    @Test
    void failureAfterSuccessReturnsStalePreviousData() {
        // TODO(loop): call (success at START), clock.advance(31 s), set both failures, call: OFFLINE, stale true, fetchedAt START, same sensors and cluster as first result
    }

    @Test
    void staleResultIsCachedFor30Seconds() {
        // TODO(loop): as above, then clock.advance(10 s), call: sensors.calls unchanged (2), still stale
    }

    @Test
    void recoveredSourcesGiveFreshOnline() {
        // TODO(loop): as the first test, then clear both failures, clock.advance(31 s), call: ONLINE, stale false, fetchedAt equals clock.instant()
    }

    @Test
    void degradedSummaryCountsAsEarlierSuccess() {
        // TODO(loop): cluster.failure set, call (DEGRADED), clock.advance(31 s), set sensors.failure too, call: stale true, sensors equal sensors.readings
    }
}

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

class HomelabSummaryServiceTest {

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
    void bothReadersOkGivesOnline() {
        // TODO(loop): ONLINE, sensors equal sensors.readings, cluster equal cluster.status, fetchedAt START, stale false
    }

    @Test
    void sensorFailureGivesDegradedWithoutSensors() {
        // TODO(loop): sensors.failure = new SourceUnavailableException("down", null): DEGRADED, sensors empty, cluster present
    }

    @Test
    void clusterFailureGivesDegradedWithoutCluster() {
        // TODO(loop): cluster.failure = new SourceUnavailableException("down", null): DEGRADED, sensors present, cluster null
    }

    @Test
    void bothFailWithoutEarlierSuccessGivesOffline() {
        // TODO(loop): both failures set: result equals HomelabSummary.offline(START)
    }

    @Test
    void anyRuntimeExceptionCountsAsFailure() {
        // TODO(loop): sensors.failure = new IllegalStateException("boom"): DEGRADED
    }

    @Test
    void callWithin29SecondsReturnsCachedSummary() {
        // TODO(loop): call, clock.advance(29 s), call again: second result isSameAs first, sensors.calls == 1, cluster.calls == 1
    }

    @Test
    void callAfter30SecondsReadsAgain() {
        // TODO(loop): call, clock.advance(30 s), call: sensors.calls == 2 and cluster.calls == 2
    }

    @Test
    void offlineResultIsAlsoCached() {
        // TODO(loop): both failures set, call, clock.advance(10 s), call: sensors.calls == 1, status OFFLINE
    }
}

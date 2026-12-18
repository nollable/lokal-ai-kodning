package nu.kson.portfolio.application.homelab;

import nu.kson.portfolio.application.homelab.port.in.GetHomelabSummaryUseCase;
import nu.kson.portfolio.application.homelab.port.out.ClusterStatusReader;
import nu.kson.portfolio.application.homelab.port.out.SensorReader;
import nu.kson.portfolio.domain.homelab.ClusterStatus;
import nu.kson.portfolio.domain.homelab.HomelabStatus;
import nu.kson.portfolio.domain.homelab.HomelabSummary;
import nu.kson.portfolio.domain.homelab.SensorReading;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public class HomelabSummaryService implements GetHomelabSummaryUseCase {

    private final SensorReader sensorReader;
    private final ClusterStatusReader clusterReader;
    private final Clock clock;
    private final Duration cacheTtl;

    private HomelabSummary cached;          // last returned summary
    private Instant cachedAt;               // when it was produced
    private HomelabSummary lastSuccessful;  // last ONLINE or DEGRADED summary

    public HomelabSummaryService(SensorReader sensorReader, ClusterStatusReader clusterReader, Clock clock, Duration cacheTtl) {
        this.sensorReader = sensorReader;
        this.clusterReader = clusterReader;
        this.clock = clock;
        this.cacheTtl = cacheTtl;
    }

    @Override
    public synchronized HomelabSummary getSummary() {
        // TODO(loop): implement SPEC 3.2:
        // 1. now = clock.instant(). If cached != null and Duration.between(cachedAt, now) < cacheTtl: return cached.
        // 2. Read sensors and cluster separately. Catch RuntimeException for each; a failure means that part is missing.
        // 3. both ok -> ONLINE; one failed -> DEGRADED (failed sensors = List.of(), failed cluster = null);
        //    both failed -> lastSuccessful != null ? lastSuccessful.asStale() : HomelabSummary.offline(now).
        // 4. new summaries use fetchedAt = now and stale = false. If ONLINE or DEGRADED, store it in lastSuccessful.
        // 5. cached = result, cachedAt = now, return result.
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

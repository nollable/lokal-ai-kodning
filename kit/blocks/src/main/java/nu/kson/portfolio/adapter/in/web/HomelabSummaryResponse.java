package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.domain.homelab.HomelabSummary;

import java.time.Instant;
import java.util.List;

public record HomelabSummaryResponse(String status, Instant fetchedAt, boolean stale, List<Sensor> sensors, Cluster cluster) {

    public record Sensor(String label, String value, String unit) {
    }

    public record Cluster(int nodesReady, int nodesTotal, int podsRunning, double cpuUsagePercent) {
    }

    public static HomelabSummaryResponse from(HomelabSummary summary) {
        List<Sensor> sensors = summary.sensors().stream()
                .map(s -> new Sensor(s.label(), s.value(), s.unit()))
                .toList();
        Cluster cluster = summary.cluster() == null ? null : new Cluster(
                summary.cluster().nodesReady(), summary.cluster().nodesTotal(),
                summary.cluster().podsRunning(), summary.cluster().cpuUsagePercent());
        return new HomelabSummaryResponse(summary.status().name(), summary.fetchedAt(), summary.stale(), sensors, cluster);
    }
}

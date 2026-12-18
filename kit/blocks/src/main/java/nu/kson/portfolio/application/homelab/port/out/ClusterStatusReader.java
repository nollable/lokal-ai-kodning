package nu.kson.portfolio.application.homelab.port.out;

import nu.kson.portfolio.domain.homelab.ClusterStatus;

public interface ClusterStatusReader {
    ClusterStatus readClusterStatus();
}

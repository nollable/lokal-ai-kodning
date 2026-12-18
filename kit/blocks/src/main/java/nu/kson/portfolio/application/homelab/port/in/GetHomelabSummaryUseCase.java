package nu.kson.portfolio.application.homelab.port.in;

import nu.kson.portfolio.domain.homelab.HomelabSummary;

public interface GetHomelabSummaryUseCase {
    HomelabSummary getSummary();
}

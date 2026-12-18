package nu.kson.portfolio.adapter.out.prometheus;

import java.util.List;
import java.util.Map;

/** Response from GET /api/v1/query. */
public record PrometheusQueryResponse(String status, Data data) {

    public record Data(String resultType, List<Result> result) {
    }

    public record Result(Map<String, String> metric, List<Object> value) {
    }
}

package nu.kson.portfolio.adapter.out.homeassistant;

import java.util.Map;

/** Response from GET /api/states/{entity_id}. Snake_case names match the JSON on purpose. */
public record HaStateResponse(String entity_id, String state, Map<String, Object> attributes) {
}

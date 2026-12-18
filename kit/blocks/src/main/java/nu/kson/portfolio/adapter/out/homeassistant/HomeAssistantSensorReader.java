package nu.kson.portfolio.adapter.out.homeassistant;

import nu.kson.portfolio.application.homelab.port.out.SensorReader;
import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import nu.kson.portfolio.domain.homelab.SensorReading;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;

@Component
public class HomeAssistantSensorReader implements SensorReader {

    private final HomeAssistantProperties properties;
    private final RestClient restClient;

    public HomeAssistantSensorReader(HomeAssistantProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        this.restClient = RestClient.builder()
                .baseUrl(String.valueOf(properties.baseUrl()))
                .requestFactory(factory)
                .defaultHeader("Authorization", "Bearer " + properties.token())
                .build();
    }

    @Override
    public List<SensorReading> readSensors() {
        // TODO(loop): implement SPEC 3.3. For each properties.sensors() in order:
        //   restClient.get().uri("/api/states/{id}", sensor.entityId()).retrieve().body(HaStateResponse.class)
        //   -> new SensorReading(sensor.entityId(), sensor.label(), response.state(), unit)
        //      where unit = attributes.get("unit_of_measurement") as String, or null if missing.
        //   catch HttpClientErrorException.NotFound -> skip this sensor
        //   catch RestClientException (all other errors, timeouts, connection refused) -> throw new SourceUnavailableException(..., e)
        throw new UnsupportedOperationException("TODO(loop)");
    }
}

package nu.kson.portfolio.adapter.out.homeassistant;

import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import nu.kson.portfolio.domain.homelab.SensorReading;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HomeAssistantSensorReaderTest {

    private WireMockServer wireMock;

    @BeforeEach
    void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
    }

    @AfterEach
    void stopWireMock() {
        wireMock.stop();
    }

    private URI baseUrl() {
        return URI.create("http://localhost:" + wireMock.port());
    }

    private HomeAssistantSensorReader reader(HomeAssistantProperties.Sensor... sensors) {
        return new HomeAssistantSensorReader(new HomeAssistantProperties(baseUrl(), "test-token", Duration.ofMillis(500), List.of(sensors)));
    }

    private void stubState(String entityId, String json) {
        wireMock.stubFor(get(urlPathEqualTo("/api/states/" + entityId)).willReturn(okJson(json)));
    }

    // Example JSON: {"entity_id":"sensor.temp","state":"21.5","attributes":{"unit_of_measurement":"C","friendly_name":"Temp"}}

    @Test
    void mapsStateAndUnitWithLabelFromConfig() {
        // TODO(loop): stub sensor.temp, reader(new HomeAssistantProperties.Sensor("sensor.temp", "Kontor")): one reading with label "Kontor", value "21.5", unit "C"
    }

    @Test
    void sendsBearerToken() {
        // TODO(loop): after readSensors: wireMock.verify(getRequestedFor(urlPathEqualTo("/api/states/sensor.temp")).withHeader("Authorization", equalTo("Bearer test-token")))
    }

    @Test
    void missingUnitGivesEmptyUnit() {
        // TODO(loop): attributes without unit_of_measurement: unit is ""
    }

    @Test
    void notFoundSensorIsSkipped() {
        // TODO(loop): sensor.a returns 404 (aResponse().withStatus(404)), sensor.b ok: only sensor.b is returned
    }

    @Test
    void serverErrorThrowsSourceUnavailable() {
        // TODO(loop): status 500: assertThatThrownBy(reader::readSensors).isInstanceOf(SourceUnavailableException.class)
    }

    @Test
    void slowResponseThrowsSourceUnavailable() {
        // TODO(loop): okJson(...).stub with .willReturn(okJson(...).withFixedDelay(2000)) (the delay goes on the RESPONSE, not on get(...)): SourceUnavailableException
    }

    @Test
    void noSensorsGivesEmptyListWithoutRequests() {
        // TODO(loop): reader() with no sensors: empty list and wireMock.getAllServeEvents() is empty
    }
}

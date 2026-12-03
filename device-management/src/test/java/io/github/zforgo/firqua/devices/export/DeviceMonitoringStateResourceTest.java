package io.github.zforgo.firqua.devices.export;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.h2.H2DatabaseTestResource;
import io.quarkus.test.junit.QuarkusTest;

import io.github.zforgo.firqua.assets.Asset;
import io.github.zforgo.firqua.assets.IpAddressAware;
import io.github.zforgo.firqua.devices.Device;
import io.github.zforgo.firqua.devices.events.DeviceMonitoringState;
import io.github.zforgo.firqua.devices.events.DeviceMonitoringStateFactory;
import io.github.zforgo.firqua.test.liquibase.LiquibaseMigration;

import static io.github.zforgo.firqua.test.liquibase.RunMode.PER_CLASS;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@LiquibaseMigration(runMode = PER_CLASS, dropFirst = true, additionalContexts = "sample-data")
@QuarkusTestResource(H2DatabaseTestResource.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestHTTPEndpoint(DeviceMonitoringStateResource.class)
class DeviceMonitoringStateResourceTest {

    @Inject
    ObjectMapper objectMapper;

    @TestHTTPResource("/export")
    @TestHTTPEndpoint(DeviceMonitoringStateResource.class)
    URI exportUri;

    @Test
    @DisplayName("An empty 200-OK response produced when no devices to export")
    @Order(Integer.MAX_VALUE)
    void emptyResponse() {
        //noinspection Convert2MethodRef
        QuarkusTransaction.requiringNew().run(() -> Device.deleteAll());

        given()
                .accept("application/x-ndjson")
                .when()
                .get(exportUri)
                .then()
                .statusCode(200)
                .contentType(startsWith("application/x-ndjson"))
                .body(emptyString());
    }

    @Test
    @DisplayName("Every exported device item matching its stored data")
    void exportedItems() throws IOException {
        try (
                var bodyStream = given()
                        .accept("application/x-ndjson")
                        .when()
                        .get(exportUri)
                        .then()
                        .statusCode(200)
                        .contentType(startsWith("application/x-ndjson"))
                        .extract().asInputStream();
                MappingIterator<DeviceMonitoringState> integrator = objectMapper.readerFor(DeviceMonitoringState.class)
                        .readValues(bodyStream)
        ) {
            var items = integrator.readAll();
            assertNotNull(items);
            assertEquals(2, items.size());
            var expected = populate(items);
            assertThat(items, containsInAnyOrder(expected));
        }
    }

    @Test
    @DisplayName("Streams the export as chunked HTTP response")
    void isStreamed() throws IOException, InterruptedException {
        try (var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            var resp = client.send(
                    HttpRequest.newBuilder(exportUri)
                            .header("Accept", "application/x-ndjson").build(),
                    HttpResponse.BodyHandlers.ofLines()
            );
            try (
                    var lines = resp.body()
            ) {
                @SuppressWarnings("MappingBeforeCount")
                long count = lines.map(l -> {
                    try {
                        return objectMapper.readValue(l, DeviceMonitoringState.class);
                    } catch (JsonProcessingException e) {
                        throw new RuntimeException(e);
                    }
                }).count();
                assertEquals("chunked", resp.headers().firstValue("Transfer-Encoding").orElse(null));
                assertTrue(resp.headers().firstValue("Content-Length").isEmpty());
                assertEquals(2, count);
            }
        }
    }

    private static DeviceMonitoringState[] populate(List<DeviceMonitoringState> items) {
        return items.stream()
                .map(item -> {
                    var device = Device.<Device<? extends Asset>> findById(item.deviceId());
                    var asset = (IpAddressAware) device.asset;
                    return DeviceMonitoringStateFactory.of(device, asset.getIpAddress().getAddress());
                })
                .toArray(DeviceMonitoringState[]::new);
    }

}

package io.github.zforgo.firqua.devices.export;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import jakarta.inject.Inject;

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
import io.github.zforgo.firqua.test.liquibase.LiquibaseMigration;

import static io.github.zforgo.firqua.test.liquibase.RunMode.PER_CLASS;
import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.both;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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
////TODO finish after rebase and refact
    @Test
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
            assertThat(items, both(everyItem(is(in(expected)))).and(containsInAnyOrder(expected)));

//            assertThat(items, containsInAnyOrder(expected));
            //TODO fine assert(s)
        }
    }

    private static List<DeviceMonitoringState> populate(List<DeviceMonitoringState> items) {
        return items.stream()
                .map(item -> {
                    var device = Device.<Device<? extends Asset>> findById(item.deviceId());
                    var asset = (IpAddressAware) device.asset;
                    return DeviceMonitoringState.of(device, asset.getIpAddress().getAddress());
                })
                .toList();
    }

    @Test
    void isStreamed() throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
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
                }).count(); // wrap the checked exception
                assertEquals(2, count);
            }
        }
    }

}

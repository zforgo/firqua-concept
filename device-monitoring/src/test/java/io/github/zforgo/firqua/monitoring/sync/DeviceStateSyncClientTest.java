package io.github.zforgo.firqua.monitoring.sync;

import java.time.Duration;
import java.util.Map;
import java.util.stream.LongStream;

import jakarta.inject.Inject;

import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.Test;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.quarkiverse.wiremock.devservice.ConnectWireMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

import io.github.zforgo.firqua.monitoring.RestClientOnlyTestProfile;
import io.github.zforgo.firqua.test.wiremock.BodyFile;

import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@TestProfile(RestClientOnlyTestProfile.class)
@ConnectWireMock(restClient = DeviceStateSyncClient.CONFIG_KEY)
class DeviceStateSyncClientTest {

    private static final String EXPORT_PATH = "/internal/devices/export";
    private static final int DEVICE_COUNT = 10;

    WireMock wiremock;

    @Inject
    @RestClient
    DeviceStateSyncClient client;

    @Test
    @BodyFile("devices-export-sample.ndjson")
    void synchronizeStreamsAllDeviceStates() {
        var expected = LongStream.rangeClosed(1, DEVICE_COUNT).mapToObj(DeviceStateSyncClientTest::device).toList();
        var result = client.synchronize()
                .collect().asList()
                .await().atMost(Duration.ofSeconds(10));

        assertThat(result, hasSize(DEVICE_COUNT));
        assertThat(result, is(expected));
        assertThat(
                result.stream().map(DeviceState::deviceId).toList(),
                contains(LongStream.rangeClosed(1, DEVICE_COUNT).boxed().toArray(Long[]::new))
        );
        assertThat(result.stream().map(DeviceState::labels).toList(), everyItem(hasEntry("env", "test")));
        assertThat(result.stream().map(DeviceState::ipAddress).toList(), everyItem(notNullValue()));

        wiremock.verifyThat(1, getRequestedFor(urlEqualTo(EXPORT_PATH)));
    }

    private static DeviceState device(long id) {
        return new DeviceState(
                id,
                id % 2 == 0 ? "SOS" : "METEO",
                1,
                id % 3 != 0,
                100L + id % 2,
                "10.0.0." + id,
                "STATION-%03d".formatted(id),
                Map.of("env", "test", "rack", "R" + id)
        );
    }
}

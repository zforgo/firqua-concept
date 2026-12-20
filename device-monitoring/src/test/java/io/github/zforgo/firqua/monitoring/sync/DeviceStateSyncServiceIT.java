package io.github.zforgo.firqua.monitoring.sync;

import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;

import jakarta.inject.Inject;

import org.infinispan.client.hotrod.RemoteCache;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.quarkiverse.wiremock.devservice.ConnectWireMock;
import io.quarkus.infinispan.client.Remote;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

import io.github.zforgo.firqua.monitoring.InfinispanTestProfile;
import io.github.zforgo.firqua.test.wiremock.BodyFile;

import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.is;

@QuarkusTest
@TestProfile(InfinispanTestProfile.class)
@ConnectWireMock(restClient = DeviceStateSyncClient.CONFIG_KEY)
@DisabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "Needs Docker for Infinispan")
class DeviceStateSyncServiceIT {

    private static final int DEVICE_COUNT = 10;

    @Inject
    DeviceStateSyncService syncService;

    @Inject
    GenerationService generationService;

    //TODO remove this when DeviceStateRegistry will be able to serve cached elements
    @Inject
    @Remote("monitoring-devices")
    @SuppressWarnings("CdiInjectionPointsInspection")
    RemoteCache<Long, Object> devicesCache;

    WireMock wiremock;

    @Test
    @BodyFile("devices-export-sample.ndjson")
    void fullSyncStoresAllDevices() throws Exception {
        var before = generationService.current();

        var generation = syncService.startFullSync()
                .toCompletableFuture()
                .get(30, TimeUnit.SECONDS);

        assertThat(generation, is(before + 1));
        assertThat(generationService.current(), is(generation));
        assertThat(
                devicesCache.keySet(),
                containsInAnyOrder(LongStream.rangeClosed(1, DEVICE_COUNT).boxed().toArray(Long[]::new))
        );
        wiremock.verifyThat(1, getRequestedFor(urlEqualTo("/internal/devices/export")));
    }
}

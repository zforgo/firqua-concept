package io.github.zforgo.firqua.monitoring.sync;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import jakarta.enterprise.inject.Any;
import jakarta.inject.Inject;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.infinispan.client.hotrod.RemoteCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;

import io.quarkus.infinispan.client.Remote;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.smallrye.reactive.messaging.memory.InMemoryConnector;
import io.smallrye.reactive.messaging.memory.InMemorySource;

import io.github.zforgo.firqua.monitoring.InfinispanTestProfile;
import io.github.zforgo.firqua.monitoring.prometheus.TargetItem;
import io.github.zforgo.firqua.monitoring.store.DeviceStateRegistry;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@QuarkusTest
@TestProfile(InfinispanTestProfile.class)
@DisabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "Needs Docker for Infinispan")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class DeviceStateSyncConsumerIT {

    @Any
    @Inject
    @SuppressWarnings("CdiInjectionPointsInspection")
    InMemoryConnector connector;

    @Inject
    @Remote("monitoring-devices")
    @SuppressWarnings("CdiInjectionPointsInspection")
    RemoteCache<Long, Object> devicesCache;

    @Inject
    DeviceStateRegistry registry;

    @Inject
    DeviceStateSyncConsumer consumer;

    private InMemorySource<ConsumerRecord<String, DeviceState>> source;

    @BeforeEach
    void setup() {
        devicesCache.clear();
        source = connector.source("device-monitoring-state");
    }

    @Test
    void itemCreated() {
        var state = new DeviceState(1L, "METEO", 1, true, 12L, "10,10,10,10", "stat", Map.of());
        var rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        rec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(rec);
        await().until(() -> devicesCache.size(), greaterThan(0));

        var targets = registry.targetItems();
        assertEquals(1, targets.size());
        assertTarget(state, targets.getFirst());
    }

    @Test
    void itemChanged() {
        var state = new DeviceState(1L, "METEO", 1, true, 12L, "10,10,10,10", "stat", Map.of());
        var rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        rec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(rec);

        state = new DeviceState(1L, "METEO", 2, false, 12L, "10,10,10,10", "stat-mod", Map.of());
        rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        rec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(rec);

        var item = new DeviceState(2L, "METEO", 2, false, 12L, "10,10,10,10", "stat-mod", Map.of());
        var itemRec = new ConsumerRecord<>("foo", 1, 1, "key", item);
        itemRec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(itemRec);

        await().until(() -> devicesCache.size(), is(2));

        var targets = registry.targetItems();
        assertEquals(2, targets.size());
        assertTarget(state, targets.getFirst());
    }

    @Test
    void itemDeleted() {
        var state = new DeviceState(1L, "METEO", 1, true, 12L, "10,10,10,10", "stat", Map.of());
        var rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        rec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(rec);

        var item = new DeviceState(2L, "METEO", 2, false, 12L, "10,10,10,10", "stat-mod", Map.of());
        var itemRec = new ConsumerRecord<>("foo", 1, 1, "key", item);
        itemRec.headers().add("eventType", "DeviceMonitoringStateChanged".getBytes(StandardCharsets.UTF_8));
        source.send(itemRec);

        await().until(() -> devicesCache.size(), is(2));

        var deleteState = new DeviceState(1L, "METEO", 2, true, 12L, "10,10,10,10", "stat", Map.of());
        var deleteRec = new ConsumerRecord<>("foo", 1, 1, "key", deleteState);
        deleteRec.headers().add("eventType", "DeviceMonitoringStateDeleted".getBytes(StandardCharsets.UTF_8));
        source.send(deleteRec);

        await().until(() -> registry.targetItems().size(), is(1));
        var targets = registry.targetItems();
        assertTarget(item, targets.getFirst());
    }

    @Test
    void missingEventType() {
        var state = new DeviceState(1L, "METEO", 1, true, 12L, "10,10,10,10", "stat", Map.of());
        var rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        var ex = assertThrows(IllegalStateException.class, () -> consumer.onRecord(rec));
        assertEquals("Missing event type", ex.getMessage());
    }

    @Test
    void unrecognizedEventType() {
        var type = "InvalidType";
        var state = new DeviceState(1L, "METEO", 1, true, 12L, "10,10,10,10", "stat", Map.of());
        var rec = new ConsumerRecord<>("foo", 1, 1, "key", state);
        rec.headers().add("eventType", type.getBytes(StandardCharsets.UTF_8));
        var ex = assertThrows(IllegalStateException.class, () -> consumer.onRecord(rec));
        assertEquals("Unrecognized event type: " + type, ex.getMessage());

    }

    private static void assertTarget(DeviceState state, TargetItem target) {
        var device = "device %d".formatted(state.deviceId());
        assertNotNull(target, () -> "Missing target for " + device);

        var expectedLabels = Map.of(
                "device_id", String.valueOf(state.deviceId()),
                "device_type", state.deviceType(),
                "station_id", state.stationId(),
                "organisation_id", String.valueOf(state.organisationId()),
                "__enabled", String.valueOf(state.enabled())
        );
        assertAll(
                device,
                () -> assertEquals(expectedLabels, target.labels()),
                () -> assertArrayEquals(new String[] { state.ipAddress() }, target.targets())
        );
    }
}

package io.github.zforgo.firqua.monitoring.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import jakarta.inject.Inject;

import org.infinispan.client.hotrod.RemoteCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;

import io.quarkus.infinispan.client.Remote;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

import io.github.zforgo.firqua.monitoring.InfinispanTestProfile;
import io.github.zforgo.firqua.monitoring.prometheus.TargetItem;
import io.github.zforgo.firqua.monitoring.store.DeviceStateRegistry;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@TestProfile(InfinispanTestProfile.class)
@DisabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "Needs Docker for Infinispan")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeviceStateRegistryIT {

    @Inject
    @Remote("monitoring-devices")
    @SuppressWarnings("CdiInjectionPointsInspection")
    RemoteCache<Long, Object> devicesCache;

    @Inject
    DeviceStateRegistry registry;

    @BeforeEach
    void setup() {
        devicesCache.clear();
    }

    @Test
    void mappedTargets() {
        assertTrue(devicesCache.isEmpty());
        var states = randomStates(10);
        states.forEach(state -> registry.applySnapshot(state, 1));
        var targets = registry.targetItems();

        assertEquals(states.size(), targets.size());

        var targetsById = targets.stream()
                .collect(Collectors.toMap(target -> target.labels().get("device_id"), Function.identity()));

        assertAll(
                states.stream().map(
                        state -> () -> assertTarget(state, targetsById.get(String.valueOf(state.deviceId())))
                )
        );
    }

    @Test
    void itemChanged() {
        assertTrue(devicesCache.isEmpty());
        var states = randomStates(10);
        states.forEach(state -> registry.applySnapshot(state, 1));
        var tmp = states.removeFirst();
        var mod = new DeviceState(
                tmp.deviceId(),
                tmp.deviceType(),
                tmp.version() + 1,
                !tmp.enabled(),
                tmp.organisationId(),
                tmp.ipAddress(),
                tmp.stationId() + "-MOD",
                tmp.labels()
        );
        states.add(mod);

        registry.applyChanged(mod, 1);

        var targets = registry.targetItems();
        assertEquals(states.size(), targets.size());
        var targetsById = targets.stream()
                .collect(Collectors.toMap(target -> target.labels().get("device_id"), Function.identity()));
        assertAll(
                states.stream().map(
                        state -> () -> assertTarget(state, targetsById.get(String.valueOf(state.deviceId())))
                )
        );
    }

    @Test
    @DisplayName("Change not applied when given version is less than the stored one")
    void itemNotChanged() {
        assertTrue(devicesCache.isEmpty());
        var states = randomStates(10);
        states.forEach(state -> registry.applySnapshot(state, 1));
        var tmp = states.getFirst();
        var mod = new DeviceState(
                tmp.deviceId(),
                tmp.deviceType(),
                -1,
                !tmp.enabled(),
                tmp.organisationId(),
                tmp.ipAddress(),
                tmp.stationId() + "-MOD",
                tmp.labels()
        );

        registry.applyChanged(mod, 1);

        var targets = registry.targetItems();
        assertEquals(states.size(), targets.size());
        var targetsById = targets.stream()
                .collect(Collectors.toMap(target -> target.labels().get("device_id"), Function.identity()));
        assertAll(
                states.stream().map(
                        state -> () -> assertTarget(state, targetsById.get(String.valueOf(state.deviceId())))
                )
        );
    }

    @Test
    void itemRemoved() {
        assertTrue(devicesCache.isEmpty());
        var states = randomStates(10);
        states.forEach(state -> registry.applySnapshot(state, 1));
        var tmp = states.removeFirst();

        registry.applyDeleted(tmp.deviceId(), tmp.version() + 1, 1);

        var targets = registry.targetItems();
        assertEquals(states.size(), targets.size());
        var targetsById = targets.stream()
                .collect(Collectors.toMap(target -> target.labels().get("device_id"), Function.identity()));
        assertAll(
                states.stream().map(
                        state -> () -> assertTarget(state, targetsById.get(String.valueOf(state.deviceId())))
                )
        );
    }

    @Test
    @DisplayName("Item not removed when given version is less than the stored one")
    void itemNotRemoved() {
        assertTrue(devicesCache.isEmpty());
        var states = randomStates(10);
        states.forEach(state -> registry.applySnapshot(state, 1));
        var tmp = states.getFirst();

        registry.applyDeleted(tmp.deviceId(), tmp.version(), 1);

        var targets = registry.targetItems();
        assertEquals(states.size(), targets.size());
        var targetsById = targets.stream()
                .collect(Collectors.toMap(target -> target.labels().get("device_id"), Function.identity()));
        assertAll(
                states.stream().map(
                        state -> () -> assertTarget(state, targetsById.get(String.valueOf(state.deviceId())))
                )
        );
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

    private static List<DeviceState> randomStates(int count) {
        return randomStates(count, 0);
    }

    private static List<DeviceState> randomStates(int count, int idOffset) {
        var rnd = new Random();
        return LongStream.range(1, count + 1).mapToObj(i -> {
            var enabled = rnd.nextBoolean();
            var id = i + idOffset;
            var type = rnd.nextBoolean() ? "METEO" : "SOS";
            var ip = "172.%d.1.%d".formatted("METEO".equals(type) ? 57 : 56, rnd.nextInt(256));

            return new DeviceState(
                    id,
                    type,
                    rnd.nextLong(0, 10),
                    enabled,
                    1L,
                    ip,
                    "%s-ST_%04d".formatted(type, id),
                    Map.of()
            );
        }).collect(Collectors.toCollection(ArrayList::new));
    }
}

package io.github.zforgo.firqua.devices.events;

import java.util.Map;
import java.util.Set;

import jakarta.inject.Inject;

import org.hamcrest.FeatureMatcher;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.h2.H2DatabaseTestResource;
import io.quarkus.test.junit.QuarkusTest;

import io.github.zforgo.firqua.assets.AssetAdminService;
import io.github.zforgo.firqua.assets.MeteoSensorAssetCreateDto;
import io.github.zforgo.firqua.assets.MeteoSensorAssetDto;
import io.github.zforgo.firqua.assets.SosAssetCreateDto;
import io.github.zforgo.firqua.assets.SosAssetDto;
import io.github.zforgo.firqua.devices.DeviceService;
import io.github.zforgo.firqua.devices.MeteoSensorDevice;
import io.github.zforgo.firqua.devices.MeteoSensorDeviceCreateDto;
import io.github.zforgo.firqua.devices.MeteoSensorDeviceDto;
import io.github.zforgo.firqua.devices.SosDeviceCreateDto;
import io.github.zforgo.firqua.organisations.OrganisationUnit;
import io.github.zforgo.firqua.test.liquibase.LiquibaseMigration;

import static io.github.zforgo.firqua.test.liquibase.RunMode.PER_CLASS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.both;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@LiquibaseMigration(runMode = PER_CLASS, dropFirst = true, additionalContexts = "sample-data")
@QuarkusTestResource(H2DatabaseTestResource.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestTransaction
class MonitoringStateChangedEventTest {

    @Inject
    AssetAdminService assetService;

    @Inject
    DeviceService deviceService;

    @Inject
    TestStateEventObserver observer;

    @Inject
    ObjectMapper objectMapper;

    @BeforeEach
    void clear() {
        observer.clear();
    }

    @Test
    @DisplayName("Outbox event fired when device created")
    void deviceCreated() {
        var ou = OrganisationUnit.<OrganisationUnit> find("slug", "OU_BAR").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No OrganisationUnit found"));
        var sosWithIp = new SosAssetCreateDto();
        sosWithIp.setIpAddress("192.168.50.51");
        sosWithIp.stationId = "SOS-TEST-001";
        sosWithIp.name = "FOO-001";
        sosWithIp.serviceProvider = "AT&T";
        sosWithIp.vendor = "J&R Technology";
        sosWithIp.model = "JR321-SC";

        var createdAsset = assertInstanceOf(SosAssetDto.class, assetService.createAsset(sosWithIp));

        var input = new SosDeviceCreateDto();
        input.organisationId = ou.id;
        input.assetId = createdAsset.id;
        input.enabled = true;
        input.name = "SOS-CREATE-001";

        var createdDevice = deviceService.createDevice(input);

        assertAll(
                () -> assertEquals(1, observer.getEvents().size()),
                () -> assertEquals("DeviceMonitoringStateChanged", observer.getEvents().getFirst().getType()),
                () -> assertEquals(createdDevice.id, observer.getEvents().getFirst().getAggregateId())
        );
        var event = assertInstanceOf(DeviceMonitoringStateChanged.class, observer.getEvents().getFirst());
        var state = assertDoesNotThrow(() -> objectMapper.treeToValue(event.getPayload(), DeviceMonitoringState.class));
        var expectedLabels = Map.of(
                "organisation_unit", ou.slug,
                "asset_name", createdAsset.name,
                "device_name", createdDevice.name
        );

        assertAll(
                () -> assertEquals(createdDevice.id, state.deviceId()),
                () -> assertEquals(0, state.version()),
                () -> assertEquals(createdDevice.type, state.deviceType()),
                () -> assertEquals(createdDevice.effectiveEnabled, state.enabled()),
                () -> assertEquals(ou.id, state.organisationId()),
                () -> assertEquals(createdAsset.ipAddress, state.ipAddress()),
                () -> assertEquals(createdAsset.stationId, state.stationId()),
                () -> assertThat(state.labels(), containsOf(expectedLabels))
        );
    }

    @Test
    @DisplayName("Outbox event fired when modified own properties of the device")
    void deviceUpdated() {
        var device = MeteoSensorDevice.<MeteoSensorDevice> find("name", "DEV-METEO-001").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No Device found"));
        var previousVersion = device.version;

        var changes = new MeteoSensorDeviceCreateDto();
        changes.assetId = device.asset.id;
        changes.organisationId = device.organisationUnit.id;
        changes.enabled = true;
        changes.name = "MET-CHANGED-001";
        var changedDevice = assertInstanceOf(MeteoSensorDeviceDto.class, deviceService.updateDevice(device.id, changes));
        assertAll(
                () -> assertEquals(1, observer.getEvents().size()),
                () -> assertEquals("DeviceMonitoringStateChanged", observer.getEvents().getFirst().getType()),
                () -> assertEquals(changedDevice.id, observer.getEvents().getFirst().getAggregateId())
        );

        var event = assertInstanceOf(DeviceMonitoringStateChanged.class, observer.getEvents().getFirst());
        var state = assertDoesNotThrow(() -> objectMapper.treeToValue(event.getPayload(), DeviceMonitoringState.class));
        var expectedLabels = Map.of(
                "organisation_unit", device.organisationUnit.slug,
                "asset_name", device.asset.name,
                "device_name", changedDevice.name
        );

        assertAll(
                () -> assertEquals(changedDevice.id, state.deviceId()),
                () -> assertEquals(changedDevice.type, state.deviceType()),
                () -> assertEquals(previousVersion + 1, state.version()),
                () -> assertEquals(changedDevice.effectiveEnabled, state.enabled()),
                () -> assertEquals(changedDevice.organisationUnit.id, state.organisationId()),
                () -> assertEquals(changedDevice.asset.ipAddress, state.ipAddress()),
                () -> assertEquals(changedDevice.asset.stationId, state.stationId()),
                () -> assertThat(state.labels(), containsOf(expectedLabels))
        );
    }

    @Test
    @DisplayName("Outbox event fired the when associated asset changed of the device")
    void relatedAssetUpdated() {
        var device = MeteoSensorDevice.<MeteoSensorDevice> find("name", "DEV-METEO-001").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No Device found"));
        var previousVersion = device.version;

        var assetChanges = new MeteoSensorAssetCreateDto();
        assetChanges.model = device.asset.model;
        assetChanges.vendor = device.asset.vendor;
        assetChanges.name = device.asset.name;
        assetChanges.enabled = device.asset.enabled;
        assetChanges.setIpAddress(device.asset.getIpAddress().getAddress());
        assetChanges.stationId = "CHANGED-STATION-ID";

        var changedAsset = assertInstanceOf(MeteoSensorAssetDto.class, assetService.updateAsset(device.asset.id, assetChanges));
        assertAll(
                () -> assertEquals(1, observer.getEvents().size()),
                () -> assertEquals("DeviceMonitoringStateChanged", observer.getEvents().getFirst().getType()),
                () -> assertEquals(device.id, observer.getEvents().getFirst().getAggregateId())
        );

        var event = assertInstanceOf(DeviceMonitoringStateChanged.class, observer.getEvents().getFirst());
        var state = assertDoesNotThrow(() -> objectMapper.treeToValue(event.getPayload(), DeviceMonitoringState.class));
        var expectedLabels = Map.of(
                "organisation_unit", device.organisationUnit.slug,
                "asset_name", changedAsset.name,
                "device_name", device.name
        );

        assertAll(
                () -> assertEquals(device.id, state.deviceId()),
                () -> assertEquals(device.type, state.deviceType()),
                () -> assertEquals(previousVersion + 1, state.version()),
                () -> assertEquals(device.isEffectiveEnabled(), state.enabled()),
                () -> assertEquals(device.organisationUnit.id, state.organisationId()),
                () -> assertEquals(changedAsset.ipAddress, state.ipAddress()),
                () -> assertEquals(changedAsset.stationId, state.stationId()),
                () -> assertThat(state.labels(), containsOf(expectedLabels))
        );
    }

    @Test
    @DisplayName("Outbox event fired the when organisation unit changed of the device")
    void organisationChanged() {
        var device = MeteoSensorDevice.<MeteoSensorDevice> find("name", "DEV-METEO-001").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No Device found"));
        var ou = OrganisationUnit.<OrganisationUnit> find("slug", "OU_BAZ").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No OrganisationUnit found"));

        assertNotEquals(ou.id, device.organisationUnit.id, "OrganisationUnit must changed");

        var previousVersion = device.version;

        var changes = new MeteoSensorDeviceCreateDto();
        changes.assetId = device.asset.id;
        changes.organisationId = ou.id;
        changes.enabled = device.enabled;
        changes.name = device.name;

        var changedDevice = assertInstanceOf(MeteoSensorDeviceDto.class, deviceService.updateDevice(device.id, changes));
        assertAll(
                () -> assertEquals(1, observer.getEvents().size()),
                () -> assertEquals("DeviceMonitoringStateChanged", observer.getEvents().getFirst().getType()),
                () -> assertEquals(changedDevice.id, observer.getEvents().getFirst().getAggregateId())
        );

        var event = assertInstanceOf(DeviceMonitoringStateChanged.class, observer.getEvents().getFirst());
        var state = assertDoesNotThrow(() -> objectMapper.treeToValue(event.getPayload(), DeviceMonitoringState.class));
        var expectedLabels = Map.of(
                "organisation_unit", ou.slug,
                "asset_name", device.asset.name,
                "device_name", changedDevice.name
        );

        assertAll(
                () -> assertEquals(changedDevice.id, state.deviceId()),
                () -> assertEquals(changedDevice.type, state.deviceType()),
                () -> assertEquals(previousVersion + 1, state.version()),
                () -> assertEquals(changedDevice.effectiveEnabled, state.enabled()),
                () -> assertEquals(changedDevice.organisationUnit.id, state.organisationId()),
                () -> assertEquals(changedDevice.asset.ipAddress, state.ipAddress()),
                () -> assertEquals(changedDevice.asset.stationId, state.stationId()),
                () -> assertThat(state.labels(), containsOf(expectedLabels))
        );
    }

    @Test
    @DisplayName("Outbox event fired the when effectiveEnabled flag changed changed of the device")
    void activationChanged() {
        var device = MeteoSensorDevice.<MeteoSensorDevice> find("name", "DEV-METEO-001").firstResultOptional()
                .orElseThrow(() -> new AssertionError("No Device found"));
        assertAll(
                "checks before modification",
                () -> assertTrue(device.enabled),
                () -> assertTrue(device.isEffectiveEnabled()),
                () -> assertTrue(device.asset.enabled)
        );
        var previousVersion = device.version;

        var assetChanges = new MeteoSensorAssetCreateDto();
        assetChanges.enabled = false;
        assetChanges.name = device.asset.name;
        assetChanges.stationId = device.asset.stationId;
        assetChanges.setIpAddress(device.asset.getIpAddress().getAddress());
        assetChanges.vendor = device.asset.vendor;
        assetChanges.model = device.asset.model;
        var changedAsset = assertInstanceOf(MeteoSensorAssetDto.class, assetService.updateAsset(device.asset.id, assetChanges));

        assertAll(
                () -> assertEquals(1, observer.getEvents().size()),
                () -> assertEquals("DeviceMonitoringStateChanged", observer.getEvents().getFirst().getType()),
                () -> assertEquals(device.id, observer.getEvents().getFirst().getAggregateId())
        );

        var event = assertInstanceOf(DeviceMonitoringStateChanged.class, observer.getEvents().getFirst());
        var state = assertDoesNotThrow(() -> objectMapper.treeToValue(event.getPayload(), DeviceMonitoringState.class));
        var expectedLabels = Map.of(
                "organisation_unit", device.organisationUnit.slug,
                "asset_name", changedAsset.name,
                "device_name", device.name
        );

        assertAll(
                () -> assertEquals(device.id, state.deviceId()),
                () -> assertEquals(device.type, state.deviceType()),
                () -> assertEquals(previousVersion + 1, state.version()),
                () -> assertFalse(state.enabled()),
                () -> assertEquals(device.organisationUnit.id, state.organisationId()),
                () -> assertEquals(changedAsset.ipAddress, state.ipAddress()),
                () -> assertEquals(changedAsset.stationId, state.stationId()),
                () -> assertThat(state.labels(), containsOf(expectedLabels))
        );
    }

    private static <K, V> Matcher<Map<K, V>> containsOf(Map<K, V> expected) {
        Matcher<Iterable<? extends Map.Entry<K, V>>> entriesMatcher = both(everyItem(is(in(expected.entrySet()))))
                .and(containsInAnyOrder(expected.entrySet().toArray()));
        return new FeatureMatcher<Map<K, V>, Set<Map.Entry<K, V>>>(entriesMatcher, "a map with entries", "entries") {

            @Override
            protected Set<Map.Entry<K, V>> featureValueOf(Map<K, V> actual) {
                return actual.entrySet();
            }
        };
    }
}

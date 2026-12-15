package io.github.zforgo.firqua.devices.events;

import java.util.Map;

import io.github.zforgo.firqua.assets.StationAware;
import io.github.zforgo.firqua.devices.Device;

public class DeviceMonitoringStateFactory {

    private DeviceMonitoringStateFactory() {
        //avoid direct instantiation
    }

    public static DeviceMonitoringState of(Device<?> device, String ipAddress) {
        String stationId = null;
        if (device.asset instanceof StationAware station) {
            stationId = station.getStationId();
        }
        var labels = Map.of(
                "organisation_unit", device.organisationUnit.slug,
                "asset_name", device.asset.name,
                "device_name", device.name
        );
        return new DeviceMonitoringState(
                device.id,
                device.type,
                device.version,
                device.isEffectiveEnabled(),
                device.organisationUnit.id,
                ipAddress,
                stationId,
                labels
        );
    }
}

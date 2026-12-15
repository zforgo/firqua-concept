package io.github.zforgo.firqua.devices.events;

import java.util.Map;

import io.github.zforgo.firqua.devices.DeviceType;

public record DeviceMonitoringState(Long deviceId, DeviceType deviceType, long version, boolean enabled,
        Long organisationId, String ipAddress, String stationId,
        Map<String, String> labels) {}

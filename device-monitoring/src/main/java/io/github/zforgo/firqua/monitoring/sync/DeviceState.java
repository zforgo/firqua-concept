package io.github.zforgo.firqua.monitoring.sync;

import java.util.Map;

public record DeviceState(Long deviceId, String deviceType, long version, boolean enabled,
        Long organisationId, String ipAddress, String stationId,
        Map<String, String> labels) {}

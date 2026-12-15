package io.github.zforgo.firqua.devices.export;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hibernate.query.TupleTransformer;

import io.github.zforgo.firqua.devices.DeviceType;
import io.github.zforgo.firqua.devices.events.DeviceMonitoringState;

public class DeviceMonitoringStateTransformer implements TupleTransformer<DeviceMonitoringState> {

    private static final String LABEL_PREFIX = "label_";
    private static final List<String> REQUIRED = List
            .of("deviceId", "deviceType", "version", "enabled", "organisationId", "ipAddress", "stationId");

    private int deviceIdIdx, deviceTypeIdx, versionIdx, enabledIdx, organisationIdIdx, ipAddressIdx, stationIdIdx;
    private int[] labelIdx;
    private String[] labelKeys;

    @Override
    public DeviceMonitoringState transformTuple(Object[] row, String[] aliases) {
        if (labelIdx == null) {
            resolve(aliases);
        }
        Map<String, String> labels = HashMap.newHashMap(labelIdx.length);
        for (int i = 0; i < labelIdx.length; i++) {
            Object v = row[labelIdx[i]];
            if (v != null) {
                labels.put(labelKeys[i], v instanceof Enum<?> e ? e.name() : v.toString());
            }
        }
        return new DeviceMonitoringState(
                (Long) row[deviceIdIdx],
                (DeviceType) row[deviceTypeIdx],
                (Long) row[versionIdx],
                (Boolean) row[enabledIdx],
                (Long) row[organisationIdIdx],
                (String) row[ipAddressIdx],
                (String) row[stationIdIdx],
                Collections.unmodifiableMap(labels)
        );
    }

    private void resolve(String[] aliases) {
        Map<String, Integer> byAlias = new HashMap<>();
        var idx = new ArrayList<Integer>();
        var keys = new ArrayList<String>();
        for (int i = 0; i < aliases.length; i++) {
            String a = aliases[i];
            if (a == null)
                continue;
            if (a.startsWith(LABEL_PREFIX)) {
                idx.add(i);
                keys.add(a.substring(LABEL_PREFIX.length()));
            } else {
                byAlias.put(a, i);
            }
        }
        var missing = REQUIRED.stream().filter(r -> !byAlias.containsKey(r)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Export query is missing aliases: " + missing);
        }
        deviceIdIdx = byAlias.get("deviceId");
        deviceTypeIdx = byAlias.get("deviceType");
        versionIdx = byAlias.get("version");
        enabledIdx = byAlias.get("enabled");
        organisationIdIdx = byAlias.get("organisationId");
        ipAddressIdx = byAlias.get("ipAddress");
        stationIdIdx = byAlias.get("stationId");
        labelIdx = idx.stream().mapToInt(Integer::intValue).toArray();
        labelKeys = keys.toArray(String[]::new);
    }
}

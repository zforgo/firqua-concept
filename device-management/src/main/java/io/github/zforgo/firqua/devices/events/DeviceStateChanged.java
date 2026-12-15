package io.github.zforgo.firqua.devices.events;

public record DeviceStateChanged(Long deviceId, Long version, Type eventType) {

    private DeviceStateChanged(Long deviceId, Type eventType) {
        this(deviceId, null, eventType);
    }

    public enum Type {
        CREATED,
        UPDATED,
        REMOVED
    }

    public static DeviceStateChanged created(Long deviceId) {
        return new DeviceStateChanged(deviceId, Type.CREATED);
    }

    public static DeviceStateChanged updated(Long deviceId) {
        return new DeviceStateChanged(deviceId, Type.UPDATED);
    }

    public static DeviceStateChanged removed(Long deviceId, long version) {
        return new DeviceStateChanged(deviceId, version, Type.REMOVED);
    }
}

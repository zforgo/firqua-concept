package io.github.zforgo.firqua.monitoring.store;

public class ConcurrentUpdateException extends RuntimeException {

    private final long deviceId;
    private final int attempts;

    public ConcurrentUpdateException(long deviceId, int attempts) {
        super("Device %d: conditional write failed after %d attempts".formatted(deviceId, attempts));
        this.deviceId = deviceId;
        this.attempts = attempts;
    }

    public long deviceId() {
        return deviceId;
    }

    public int attempts() {
        return attempts;
    }
}

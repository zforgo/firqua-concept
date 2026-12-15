package io.github.zforgo.firqua.monitoring.sync.lock;

public class LockUnavailableException extends RuntimeException {

    public LockUnavailableException(String name, String holder) {
        this("Unable to acquire lock by name [%s] for holder [%s]".formatted(name, holder));
    }

    public LockUnavailableException(String message) {
        super(message);
    }
}

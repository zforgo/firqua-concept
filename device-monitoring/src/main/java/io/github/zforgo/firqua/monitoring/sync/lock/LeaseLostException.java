package io.github.zforgo.firqua.monitoring.sync.lock;

public class LeaseLostException extends RuntimeException {

    LeaseLostException(String name) {
        super("Unable to renew lock by name [%s]".formatted(name));
    }
}

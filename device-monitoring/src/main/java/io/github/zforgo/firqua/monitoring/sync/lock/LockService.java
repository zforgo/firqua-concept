package io.github.zforgo.firqua.monitoring.sync.lock;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.infinispan.client.hotrod.Flag;
import org.infinispan.client.hotrod.RemoteCache;

import io.quarkus.infinispan.client.Remote;
import io.quarkus.logging.Log;

import io.github.zforgo.firqua.monitoring.sync.SyncConfig;

@ApplicationScoped
public class LockService {

    private final Duration lockTimeout;
    private final long renewInterval;

    @Inject
    @Remote("monitoring-sync-locks")
    @SuppressWarnings("CdiInjectionPointsInspection")
    RemoteCache<String, String> locks;

    @Inject
    LockService(SyncConfig syncConfig) {
        lockTimeout = syncConfig.lockTimeout();
        renewInterval = syncConfig.renewInterval()
                .or(() -> Optional.of(Duration.ofNanos(lockTimeout.toNanos() / 3)))
                .filter(r -> lockTimeout.compareTo(r) >= 0)
                .orElseThrow(() -> new IllegalStateException("Renew interval must not be greater than lockTimeout"))
                .toNanos();

        Log.debugf("Lock configured as lock timeout: %d ms, renew interval: %d nanos", lockTimeout.toMillis(), renewInterval);
    }

    public <T> CompletionStage<T> withLock(String name, Executor executor, Supplier<T> work) {
        var token = acquire(name);
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return work.get();
                } finally {
                    release(name, token);
                }
            }, executor);
        } catch (RejectedExecutionException e) {
            release(name, token);
            throw e;
        }
    }

    private String acquire(String name) {
        var token = UUID.randomUUID().toString();
        var holder = locks.withFlags(Flag.FORCE_RETURN_VALUE)
                .putIfAbsent(name, token, lockTimeout.toSeconds(), TimeUnit.SECONDS);
        if (holder != null) {
            throw new LockUnavailableException(name, holder);
        }
        return token;
    }

    private void release(String name, String token) {
        Optional.ofNullable(locks.getWithMetadata(name))
                .filter(metadata -> token.equals(metadata.getValue()))
                .ifPresent(metadata -> locks.removeWithVersion(name, metadata.getVersion()));
    }
}

package io.github.zforgo.firqua.monitoring.sync.lock;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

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

    @FunctionalInterface
    public interface Heartbeat {

        void touch(); // throws LeaseLostException
    }

    @FunctionalInterface
    public interface LockedWork<T> {

        T run(Heartbeat heartbeat);
    }

    private static final class Lease {

        final String name;
        final String token;
        long lastRenewal = System.nanoTime();

        Lease(String name, String token) {
            this.name = name;
            this.token = token;
        }
    }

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

    public <T> CompletionStage<T> withLock(String name, Executor executor, LockedWork<T> work) {
        var lease = acquire(name);
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return work.run(() -> keepAlive(lease));
                } finally {
                    release(lease);
                }
            }, executor);
        } catch (RejectedExecutionException e) {
            release(lease);
            throw e;
        }
    }

    public <T> T withLock(String name, LockedWork<T> work) {
        var lease = acquire(name);
        try {
            return work.run(() -> keepAlive(lease));
        } finally {
            release(lease);
        }
    }

    private Lease acquire(String name) {
        var token = UUID.randomUUID().toString();
        var holder = locks.withFlags(Flag.FORCE_RETURN_VALUE)
                .putIfAbsent(name, token, lockTimeout.toSeconds(), TimeUnit.SECONDS);
        if (holder != null) {
            throw new LockUnavailableException(name, holder);
        }
        return new Lease(name, token);
    }

    private void keepAlive(Lease lease) {
        long now = System.nanoTime();
        if (now - lease.lastRenewal < renewInterval) {
            return;
        }

        Optional.ofNullable(locks.getWithMetadata(lease.name))
                .filter(metadata -> lease.token.equals(metadata.getValue()))
                .map(
                        metadata -> locks.replaceWithVersion(
                                lease.name, lease.token,
                                metadata.getVersion(), (int) lockTimeout.toSeconds()
                        )
                )
                .filter(Boolean.TRUE::equals)
                .orElseThrow(() -> new LeaseLostException(lease.name));

        lease.lastRenewal = now;
    }

    private void release(Lease lease) {
        Optional.ofNullable(locks.getWithMetadata(lease.name))
                .filter(metadata -> lease.token.equals(metadata.getValue()))
                .ifPresent(metadata -> locks.removeWithVersion(lease.name, metadata.getVersion()));
    }
}

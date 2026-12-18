package io.github.zforgo.firqua.monitoring.sync;

import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.rest.client.inject.RestClient;

import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.virtual.threads.VirtualThreads;

import io.github.zforgo.firqua.monitoring.store.DeviceStateRegistry;
import io.github.zforgo.firqua.monitoring.sync.lock.LockService;
import io.github.zforgo.firqua.monitoring.sync.lock.LockUnavailableException;

@ApplicationScoped
public class DeviceStateSyncService {

    @Inject
    SyncConfig config;

    @Inject
    LockService lockService;

    @Inject
    GenerationService generationService;

    @Inject
    DeviceStateRegistry deviceStore;

    @Inject
    @RestClient
    DeviceStateSyncClient syncClient;

    @Inject
    @VirtualThreads
    @SuppressWarnings("CdiInjectionPointsInspection")
    ExecutorService executor;

    public CompletionStage<Long> startFullSync() {

        if (!config.fullSync().enabled()) {
            throw new FullSyncDisabledException();
        }

        return lockService.withLock(
                "full-sync", executor, () -> {
                    final var next = generationService.next();
                    syncClient.synchronize()
                            .ifNoItem().after(config.fullSync().stallTimeout()).fail()
                            .emitOn(executor)
                            .onItem().invoke(s -> deviceStore.applySnapshot(s, next))
                            .onItem().ignoreAsUni()
                            .await().indefinitely();
                    deviceStore.sweep(next);
                    return next;
                }
        );
    }

    void onStart(@Observes StartupEvent ev) {
        generationService.current();

        if (!config.fullSync().runOnStartup()) {
            return;
        }
        var startedAt = System.nanoTime();
        try {
            startFullSync().whenComplete((nextGen, error) -> {
                var duration = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
                if (error == null) {
                    Log.infof("Startup full sync finished: generation=%d, took %d ms", nextGen, duration);
                } else {
                    Log.errorf(error, "Startup full sync failed after %d ms", duration, error);
                }
            });
            Log.info("Startup full sync started");
        } catch (LockUnavailableException e) {
            Log.info("Startup full sync skipped: already running on another instance");
        }
    }
}

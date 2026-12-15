package io.github.zforgo.firqua.monitoring.sync;

import java.util.concurrent.ExecutorService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.rest.client.inject.RestClient;

import io.quarkus.virtual.threads.VirtualThreads;

import io.github.zforgo.firqua.monitoring.sync.lock.LockService;

@ApplicationScoped
public class DeviceStateSyncService {

    @Inject
    LockService lockService;

    @Inject
    GenerationService generationService;

    @Inject
    @RestClient
    DeviceStateSyncClient syncClient;

    @Inject
    @VirtualThreads
    ExecutorService executor;

    public void fullSync() {
        lockService.withLock(
                "full-sync", executor, heartbeat -> {
                    var base = generationService.current();
                    var next = base + 1;
//					TODO finish
//					syncClient.synchronize().emitOn(executor)
//							.onItem().invoke(heartbeat::touch)
//							.onItem().transform()
                    return generationService.advance(base);
                }
        );
    }
    //    @Inject
    //    @Remote("myCache")
    //    RemoteCache<String, Long> cache;

}

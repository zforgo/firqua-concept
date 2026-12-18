package io.github.zforgo.firqua.monitoring.sync;

import jakarta.enterprise.context.ApplicationScoped;

import org.infinispan.client.hotrod.RemoteCacheManager;
import org.infinispan.client.hotrod.RemoteCounterManagerFactory;
import org.infinispan.counter.api.CounterConfiguration;
import org.infinispan.counter.api.CounterType;
import org.infinispan.counter.api.Storage;
import org.infinispan.counter.api.SyncStrongCounter;

@ApplicationScoped
public class GenerationService {

    private static final String counterCache = "monitoring-generation";
    private final SyncStrongCounter generation;

    @SuppressWarnings("CdiInjectionPointsInspection")
    public GenerationService(RemoteCacheManager cacheManager) {
        var counterManager = RemoteCounterManagerFactory.asCounterManager(cacheManager);
        counterManager.defineCounter(
                counterCache,
                CounterConfiguration.builder(CounterType.UNBOUNDED_STRONG)
                        .initialValue(0L)
                        .storage(Storage.PERSISTENT)
                        .build()
        );
        this.generation = counterManager.getStrongCounter(counterCache).sync();
    }

    public long current() {
        return generation.getValue();
    }

    public long next() {
        return generation.incrementAndGet();
    }

}

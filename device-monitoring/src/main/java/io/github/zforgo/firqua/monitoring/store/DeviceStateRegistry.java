package io.github.zforgo.firqua.monitoring.store;

import java.util.function.UnaryOperator;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.infinispan.client.hotrod.Flag;
import org.infinispan.client.hotrod.RemoteCache;

import io.quarkus.infinispan.client.Remote;

import io.github.zforgo.firqua.monitoring.sync.DeviceState;

@ApplicationScoped
public class DeviceStateRegistry {

    private static final int RETRY_MAX_ATTEMPT = 3;

    @Inject
    @Remote("monitoring-devices")
    @SuppressWarnings("CdiInjectionPointsInspection")
    RemoteCache<Long, DeviceEntry> devicesCache;

    public void applySnapshot(DeviceState state, long gen) {
        upsert(state.deviceId(), stored -> {
            if (stored == null) {
                return DeviceEntry.live(state, gen);
            }
            var nextGen = Math.max(stored.generation(), gen);
            var storedWins = stored.version() > state.version() || (stored.deleted() && stored.version() == state.version());
            if (storedWins) {
                return stored.generation() < gen ? stored.withGeneration(nextGen) : null;
            }
            return DeviceEntry.live(state, nextGen);
        });
    }

    public int sweep(long gen) {
        return devicesCache.query("DELETE FROM monitoring.DeviceEntry e where e.deleted = true or e.generation < :gen")
                .setParameter("gen", gen)
                .executeStatement();
    }

    private void upsert(long deviceId, UnaryOperator<DeviceEntry> executive) {
        for (int attempt = 0; attempt < RETRY_MAX_ATTEMPT; attempt++) {
            var metadata = devicesCache.getWithMetadata(deviceId);
            var entry = executive.apply(metadata == null ? null : metadata.getValue());
            if (entry == null) {
                return;
            }
            boolean written = (metadata == null)
                    ? devicesCache.withFlags(Flag.FORCE_RETURN_VALUE).putIfAbsent(deviceId, entry) == null
                    : devicesCache.replaceWithVersion(deviceId, entry, metadata.getVersion());
            if (written) {
                return;
            }
        }
        throw new ConcurrentUpdateException(deviceId, RETRY_MAX_ATTEMPT);
    }
}

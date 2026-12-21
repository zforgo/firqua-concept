package io.github.zforgo.firqua.monitoring.store;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.infinispan.client.hotrod.Flag;
import org.infinispan.client.hotrod.RemoteCache;

import io.quarkus.infinispan.client.Remote;

import io.github.zforgo.firqua.monitoring.prometheus.TargetItem;
import io.github.zforgo.firqua.monitoring.sync.DeviceState;

import static java.util.function.Predicate.not;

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

    public void applyChanged(DeviceState s, long gen) {
        upsert(s.deviceId(), stored -> {
            if (stored != null && stored.version() >= s.version()) {
                return null;
            }
            var nextGen = stored == null ? gen : Math.max(stored.generation(), gen);
            return DeviceEntry.live(s, nextGen);
        });
    }

    public void applyDeleted(long deviceId, long version, long gen) {
        upsert(deviceId, stored -> {
            if (stored != null && stored.version() >= version) {
                return null;
            }
            var nextGen = stored == null ? gen : Math.max(stored.generation(), gen);
            return DeviceEntry.tombstone(deviceId, version, nextGen);
        });
    }

    public int sweep(long gen) {
        return devicesCache.query("DELETE FROM monitoring.DeviceEntry e where e.deleted = true or e.generation < :gen")
                .setParameter("gen", gen)
                .executeStatement();
    }

    public List<TargetItem> targetItems() {
        return devicesCache.values().stream()
                .filter(not(DeviceEntry::deleted))
                .map(DeviceStateRegistry::toTargetItem)
                .toList();
    }

    private static TargetItem toTargetItem(DeviceEntry entry) {
        var labels = Map.of(
                "device_id", String.valueOf(entry.deviceId()),
                "device_type", entry.deviceState().deviceType(),
                "organisation_id", String.valueOf(entry.deviceState().organisationId()),
                "station_id", String.valueOf(entry.deviceState().stationId()),
                "__enabled", Boolean.toString(entry.deviceState().enabled())

        );
        return new TargetItem(entry.deviceState().ipAddress(), labels);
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

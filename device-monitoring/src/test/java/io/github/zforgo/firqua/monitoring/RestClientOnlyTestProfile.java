package io.github.zforgo.firqua.monitoring;

import java.util.Map;

import io.quarkus.test.junit.QuarkusTestProfile;

import io.github.zforgo.firqua.monitoring.prometheus.BlackboxExporterResource;
import io.github.zforgo.firqua.monitoring.sync.DeviceStateSyncConsumer;
import io.github.zforgo.firqua.monitoring.sync.DeviceStateSyncResource;
import io.github.zforgo.firqua.monitoring.sync.DeviceStateSyncService;
import io.github.zforgo.firqua.monitoring.sync.GenerationService;

public class RestClientOnlyTestProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "quarkus.arc.exclude-types", String.join(
                        ",",
                        "io.github.zforgo.firqua.monitoring.store.**",
                        "io.github.zforgo.firqua.monitoring.sync.lock.**",
                        BlackboxExporterResource.class.getName(),
                        DeviceStateSyncConsumer.class.getName(),
                        GenerationService.class.getName(),
                        DeviceStateSyncService.class.getName(),
                        DeviceStateSyncResource.class.getName()
                )
        );
    }
}

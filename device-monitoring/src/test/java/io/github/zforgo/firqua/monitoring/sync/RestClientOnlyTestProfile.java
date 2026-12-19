package io.github.zforgo.firqua.monitoring.sync;

import java.util.Map;

import io.quarkus.test.junit.QuarkusTestProfile;

public class RestClientOnlyTestProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "quarkus.arc.exclude-types", String.join(
                        ",",
                        "io.github.zforgo.firqua.monitoring.store.**",
                        "io.github.zforgo.firqua.monitoring.sync.lock.**",
                        GenerationService.class.getName(),
                        DeviceStateSyncService.class.getName(),
                        DeviceStateSyncResource.class.getName()
                )
        );
    }
}

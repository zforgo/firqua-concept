package io.github.zforgo.firqua.monitoring.sync;

import java.util.Map;

import io.quarkus.test.junit.QuarkusTestProfile;

public class InfinispanTestProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "quarkus.infinispan-client.start-client", "true",
                "quarkus.infinispan-client.use-schema-registration", "true",
                "quarkus.infinispan-client.devservices.enabled", "true",
                "quarkus.infinispan-client.devservices.image-name", "quay.io/infinispan/server:16.3",
                "quarkus.infinispan-client.devservices.config-files", "infinispan/device-monitoring-caches.xml"
        );
    }
}

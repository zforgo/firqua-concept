package io.github.zforgo.firqua.monitoring.sync;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import io.quarkus.logging.Log;

import io.github.zforgo.firqua.monitoring.store.DeviceStateRegistry;

import static java.util.function.Predicate.not;

@ApplicationScoped
public class DeviceStateSyncConsumer {

    @Inject
    DeviceStateRegistry stateRegistry;
    @Inject
    GenerationService generationService;

    @Incoming("device-monitoring-state")
    public void onRecord(ConsumerRecord<String, DeviceState> rec) {
        var type = header(rec, "eventType");
        var gen = generationService.current();
        var state = rec.value();
        switch (type) {
            case null -> throw new IllegalStateException("Missing event type");
            case "DeviceMonitoringStateDeleted" -> stateRegistry.applyDeleted(state.deviceId(), state.version(), gen);
            case "DeviceMonitoringStateChanged" -> stateRegistry.applyChanged(state, gen);
            default -> throw new IllegalStateException("Unrecognized event type: " + type);
        }
        Log.infof("Processed [%s] message with id [%s] message", type, rec.key());
    }

    private static String header(ConsumerRecord<?, ?> rec, String headerName) {
        return Optional.of(rec)
                .map(ConsumerRecord::headers)
                .map(h -> h.lastHeader(headerName))
                .filter(not(header -> header.value() == null))
                .map(h -> new String(h.value(), StandardCharsets.UTF_8))
                .orElse(null);
    }
}

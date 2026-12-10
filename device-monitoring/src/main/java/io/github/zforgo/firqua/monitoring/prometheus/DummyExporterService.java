package io.github.zforgo.firqua.monitoring.prometheus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Just for demonstration purpose. Remove right after is possible.
 */
@ApplicationScoped
public class DummyExporterService implements ExporterService {

    private final List<TargetItem> allTargets;
    private static final AtomicLong counter = new AtomicLong();

    DummyExporterService() {
        var rnd = new Random();
        allTargets = IntStream.range(1, 25).mapToObj(i -> {
            var enabled = rnd.nextBoolean();
            var type = rnd.nextBoolean() ? "METEO" : "SOS";
            var ip = "172.%d.1.%d".formatted("METEO".equals(type) ? 57 : 56, rnd.nextInt(256));
            var labels = Map.of(
                    "device_id", String.valueOf(i),
                    "device_type", type,
                    "organisation_id", String.valueOf((i % 2)),
                    "__enabled", Boolean.toString(enabled)
            );
            return new TargetItem(ip, labels);
        }).toList();
    }

    @Override
    public List<TargetItem> getTargets() {
        var count = counter.incrementAndGet();
        if (count > 1 && count % 4 == 0) {
            throw new IllegalStateException("Testing error response ");
        }
        if (count == 1 || count % 3 == 0) {
            return allTargets.subList(0, 15);
        } else {
            var copy = new ArrayList<>(allTargets);
            Collections.shuffle(copy);
            return copy.subList(0, 9);
        }
    }
}

package io.github.zforgo.firqua.monitoring.prometheus;

import java.util.Collections;
import java.util.Map;

public record TargetItem(String[] targets, Map<String, String> labels) {

    public TargetItem(String target, Map<String, String> labels) {
        this(Collections.singleton(target).toArray(new String[0]), labels);
    }
}

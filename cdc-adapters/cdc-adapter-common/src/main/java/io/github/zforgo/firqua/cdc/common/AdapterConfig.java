package io.github.zforgo.firqua.cdc.common;

import java.util.List;

import io.smallrye.config.ConfigMapping;

@ConfigMapping(prefix = "cdc.adapter")
public interface AdapterConfig {

    List<MetricConfig> metrics();

    interface MetricConfig {

        String source();

        String target();

        String targetUnit();
    }
}

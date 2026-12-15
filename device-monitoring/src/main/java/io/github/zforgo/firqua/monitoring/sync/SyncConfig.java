package io.github.zforgo.firqua.monitoring.sync;

import java.time.Duration;
import java.util.Optional;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "sync")
public interface SyncConfig {

    @WithDefault("60s")
    Duration lockTimeout();

    Optional<Duration> renewInterval();
}

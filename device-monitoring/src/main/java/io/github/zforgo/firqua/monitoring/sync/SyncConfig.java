package io.github.zforgo.firqua.monitoring.sync;

import java.time.Duration;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "sync")
public interface SyncConfig {

    LockConfig lock();

    interface LockConfig {

        @WithDefault("60s")
        Duration timeout();
    }
}

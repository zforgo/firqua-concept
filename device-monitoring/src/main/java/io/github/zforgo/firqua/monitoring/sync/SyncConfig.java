package io.github.zforgo.firqua.monitoring.sync;

import java.time.Duration;

import jakarta.validation.constraints.AssertTrue;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "sync")
public interface SyncConfig {

    LockConfig lock();

    FullSyncConfig fullSync();

    interface LockConfig {

        @WithDefault("60s")
        Duration timeout();
    }

    interface FullSyncConfig {

        @WithDefault("true")
        boolean enabled();

        @WithDefault("false")
        boolean runOnStartup();

        @WithDefault("10s")
        Duration stallTimeout();

        @AssertTrue(message = "sync.full-sync.run-on-startup requires sync.full-sync.enabled=true")
        default boolean startOnlyWhenEnabled() {
            return enabled() || !runOnStartup();
        }
    }
}

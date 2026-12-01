package io.github.zforgo.firqua.devices.export;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "export")
public interface ExportConfig {

    FlushConfig flush();

    interface FlushConfig {

        @WithDefault("true")
        boolean enabled();

        @WithDefault("1000")
        int flushSize();
    }
}

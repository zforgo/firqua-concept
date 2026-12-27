package io.github.zforgo.firqua.cdc.meteo;

import java.util.Objects;

import io.github.zforgo.firqua.cdc.common.CapturedSource;

public sealed interface ProcessResult {

    record Success(NormalizedMetric metric) implements ProcessResult {}

    record Failure(CapturedSource source, String error, Number errorCode) implements ProcessResult {

        public Failure {
            Objects.requireNonNull(source, "source is required");
        }

        public Failure(CapturedSource source) {
            this(source, null, null);
        }

        public Failure(CapturedSource source, String error) {
            this(source, error, null);
        }
    }

    record Skipped() {}
}

package io.github.zforgo.firqua.cdc.meteo;

import java.math.BigDecimal;
import java.time.Instant;

public record NormalizedMetric(long stationId, Instant measureTime, BigDecimal value, String metricName, String unit) {}

package io.github.zforgo.firqua.monitoring.prometheus;

import java.util.List;

public interface ExporterService {

    List<TargetItem> getTargets();
}

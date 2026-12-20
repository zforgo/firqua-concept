package io.github.zforgo.firqua.monitoring.store;

import org.infinispan.api.annotations.indexing.Basic;
import org.infinispan.api.annotations.indexing.Indexed;
import org.infinispan.protostream.annotations.Proto;
import org.infinispan.protostream.annotations.ProtoField;

import io.github.zforgo.firqua.monitoring.sync.DeviceState;

@Proto
@Indexed
record DeviceEntry(long deviceId, long version, @Basic long generation,
        @Basic @ProtoField(defaultValue = "false") boolean deleted, DeviceState deviceState) {

    static DeviceEntry live(DeviceState s, long generation) {
        return new DeviceEntry(s.deviceId(), s.version(), generation, false, s);
    }

    static DeviceEntry tombstone(long deviceId, long version, long generation) {
        return new DeviceEntry(deviceId, version, generation, true, null);
    }

    DeviceEntry withGeneration(long generation) {
        return new DeviceEntry(deviceId, version, generation, deleted, deviceState);
    }
}

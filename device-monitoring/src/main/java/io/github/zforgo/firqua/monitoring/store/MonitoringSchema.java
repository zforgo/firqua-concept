package io.github.zforgo.firqua.monitoring.store;

import org.infinispan.protostream.GeneratedSchema;
import org.infinispan.protostream.annotations.ProtoSchema;
import org.infinispan.protostream.annotations.ProtoSyntax;
import org.infinispan.protostream.types.java.CommonTypes;

import io.github.zforgo.firqua.monitoring.sync.DeviceState;

@ProtoSchema(syntax = ProtoSyntax.PROTO3,
        dependsOn = CommonTypes.class,
        schemaPackageName = "monitoring",
        includeClasses = { DeviceEntry.class, DeviceState.class })
public interface MonitoringSchema extends GeneratedSchema {}

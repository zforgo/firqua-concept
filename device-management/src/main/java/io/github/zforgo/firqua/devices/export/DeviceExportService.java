package io.github.zforgo.firqua.devices.export;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.Tuple;
import jakarta.transaction.Transactional;

import org.hibernate.ScrollMode;
import org.hibernate.ScrollableResults;

import io.github.zforgo.firqua.assets.AssetType;
import io.github.zforgo.firqua.devices.Device;
import io.github.zforgo.firqua.devices.events.DeviceMonitoringState;

@ApplicationScoped
public class DeviceExportService {

    @Inject
    DeviceExportQuery query;

    @Transactional(Transactional.TxType.MANDATORY)
    ScrollableResults<DeviceMonitoringState> results() {
        return Device.getSession()
                .createSelectionQuery(query.query(), Tuple.class)
                .setTupleTransformer(new DeviceMonitoringStateTransformer())
                .setParameterList("types", AssetType.IP_ADDRESS_AWARE)
                .setFetchSize(2_000)
                .setReadOnly(true)
                .scroll(ScrollMode.FORWARD_ONLY);
    }

}

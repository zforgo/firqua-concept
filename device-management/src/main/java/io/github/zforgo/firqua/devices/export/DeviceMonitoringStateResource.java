package io.github.zforgo.firqua.devices.export;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.StreamingOutput;

import org.jboss.resteasy.reactive.common.util.RestMediaType;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import io.quarkus.logging.Log;
import io.quarkus.narayana.jta.QuarkusTransaction;

import io.github.zforgo.firqua.devices.events.DeviceMonitoringState;

@Path("/internal/devices")
public class DeviceMonitoringStateResource {

    @Inject
    ObjectMapper mapper;

    @Inject
    DeviceExportService exportService;

    @Inject
    ExportConfig exportConfig;

    @GET
    @Path("export")
    @Produces(RestMediaType.APPLICATION_NDJSON)
    public StreamingOutput export() {
        return out -> QuarkusTransaction.requiringNew().run(() -> exportDevices(out));
    }

    private void exportDevices(OutputStream out) {
        try (
                var results = exportService.results();
                var writer = mapper.writerFor(DeviceMonitoringState.class)
                        .without(SerializationFeature.FLUSH_AFTER_WRITE_VALUE)
                        .withRootValueSeparator("\n").writeValues(out)
        ) {
            var count = 0;
            while (results.next()) {
                writer.write(results.get());
                if (exportConfig.flush().enabled() && ++count % exportConfig.flush().flushSize() == 0) {
                    writer.flush();
                }
            }
            Log.infof("Exported %d items", count);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

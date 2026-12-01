package io.github.zforgo.firqua.devices.export;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.StreamingOutput;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;

import io.quarkus.narayana.jta.QuarkusTransaction;

import io.github.zforgo.firqua.devices.events.DeviceMonitoringState;

@Path("/internal/devices")
public class DeviceMonitoringStateResource {

    private static final int BUFFER_SIZE = 60 * 1024;

    @Inject
    ObjectMapper mapper;

    @Inject
    DeviceExportService exportService;

    @GET
    @Path("export")
    @Produces(MediaType.APPLICATION_JSON)
    public StreamingOutput export() {
        var writer = mapper.writerFor(DeviceMonitoringState.class)
                .without(SerializationFeature.FLUSH_AFTER_WRITE_VALUE);
        return out -> QuarkusTransaction.requiringNew().run(() -> exportDevices(out, writer));
    }

    private void exportDevices(OutputStream out, ObjectWriter writer) {
        try (
                var results = exportService.results();
                var generator = mapper.getFactory().createGenerator(new BufferedOutputStream(out, BUFFER_SIZE))
        ) {
            generator.writeStartArray();
            while (results.next()) {
                writer.writeValue(generator, results.get());
            }
            generator.writeEndArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

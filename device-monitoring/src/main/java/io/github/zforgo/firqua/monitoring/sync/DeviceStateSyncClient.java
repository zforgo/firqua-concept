package io.github.zforgo.firqua.monitoring.sync;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;
import org.jboss.resteasy.reactive.RestStreamElementType;
import org.jboss.resteasy.reactive.common.util.RestMediaType;

import io.smallrye.mutiny.Multi;

@RegisterRestClient(configKey = DeviceStateSyncClient.CONFIG_KEY)
@Path("/internal/devices")
public interface DeviceStateSyncClient {

    String CONFIG_KEY = "device-management";

    @GET
    @Produces(RestMediaType.APPLICATION_NDJSON)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    @Path("export")
    Multi<DeviceState> synchronize();
}

package io.github.zforgo.firqua.monitoring.prometheus;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/blackbox")
public class BlackboxExporterResource {

    @Inject
    ExporterService exporterService;

    @GET
    @Path("/targets")
    @Produces(MediaType.APPLICATION_JSON)
    public List<TargetItem> listTargets() {
        return exporterService.getTargets();
    }
}

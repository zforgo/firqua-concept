package io.github.zforgo.firqua.monitoring.sync;

import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import io.smallrye.common.annotation.RunOnVirtualThread;

import io.github.zforgo.firqua.monitoring.sync.lock.LockUnavailableException;

@Path("/sync")
public class DeviceStateSyncResource {

    @Inject
    DeviceStateSyncService syncService;

    @POST
    @RunOnVirtualThread
    public Response fullSync() {
        syncService.startFullSync();
        return Response.accepted().build();
    }

    @ServerExceptionMapper
    public Response locked(FullSyncDisabledException e) {
        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                .type(MediaType.TEXT_PLAIN_TYPE)
                .entity("Full sync is currently disabled")
                .build();
    }

    @ServerExceptionMapper
    public Response locked(LockUnavailableException e) {
        return Response.status(Response.Status.CONFLICT)
                .type(MediaType.TEXT_PLAIN_TYPE)
                .entity(e.getMessage())
                .build();
    }
}

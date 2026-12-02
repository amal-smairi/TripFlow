package enit.vol.api;

import java.util.List;
import java.util.UUID;

import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;

import enit.vol.domain.Vol;
import enit.vol.exceptions.*;
import enit.vol.service.VolService;

@Path("/api/vols")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VolResource {

    @Inject
    VolService service;

    @GET
    public List<Vol> findAll() {
        return service.findAll();
    }

    @GET
    @Path("/{id}")
    public Vol findById(@PathParam("id") UUID id) throws EntityNotFoundException {
        return service.findById(id);
    }

    @POST
    public Vol create(Vol vol) throws EntityAlreadyExistsException, InvalidOperationException {
        return service.create(vol);
    }

    @PUT
    public Vol update(Vol vol)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        return service.update(vol);
    }

    @DELETE
    @Path("/{id}")
    public void delete(@PathParam("id") UUID id) {
        service.remove(id);
    }

    @POST
    @Path("/{id}/reserver")
    public Vol reserver(@PathParam("id") UUID id)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        return service.reserver(id);
    }

    @POST
    @Path("/{id}/liberer")
    public Vol liberer(@PathParam("id") UUID id)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        return service.liberer(id);
    }
}

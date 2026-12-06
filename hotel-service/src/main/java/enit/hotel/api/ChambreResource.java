package enit.hotel.api;

import java.util.List;
import java.util.UUID;

import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;

import enit.hotel.domain.Chambre;
import enit.hotel.exceptions.*;
import enit.hotel.service.ChambreService;

@Path("/api/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChambreResource {

    @Inject
    ChambreService service;

    @GET
    public List<Chambre> findall() {
        return service.findAll();
    }

    @GET
    @Path("/{id}")
    public Chambre findById(@PathParam("id") UUID id) throws EntityNotFoundException {
        return service.findById(id);
    }

    @POST
    public Chambre create(Chambre x) throws EntityAlreadyExistsException, InvalidOperationException {
        return service.create(x);
    }

    @PUT
    public Chambre update(Chambre x) throws EntityNotFoundException, InvalidOperationException {
        return service.update(x);
    }

    @DELETE
    @Path("/{id}")
    public void delete(@PathParam("id") UUID id) {
        service.remove(id);
    }

    @POST
    @Path("/{id}/reserver")
    public Chambre reserver(@PathParam("id") UUID id)
            throws EntityNotFoundException, InvalidOperationException {
        return service.reserver(id);
    }

    @POST
    @Path("/{id}/liberer")
    public Chambre liberer(@PathParam("id") UUID id)
            throws EntityNotFoundException, InvalidOperationException {
        return service.liberer(id);
    }

}

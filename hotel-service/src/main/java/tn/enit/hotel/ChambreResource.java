package tn.enit.hotel;

import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;

@Path("/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChambreResource {

    @GET
    public List<Chambre> list() {
        return Chambre.listAll();
    }

    @GET
    @Path("{id}")
    public Chambre get(@PathParam("id") Long id) {
        Chambre c = Chambre.findById(id);
        if (c == null) throw new NotFoundException("Chambre introuvable");
        return c;
    }

    @POST
    @Transactional
    public Response create(Chambre c) {
        c.id = null;
        c.persist();
        return Response.status(Response.Status.CREATED).entity(c).build();
    }

    @PUT
    @Path("{id}")
    @Transactional
    public Chambre update(@PathParam("id") Long id, Chambre data) {
        Chambre c = get(id);
        c.type = data.type;
        c.capacite = data.capacite;
        c.nombreDispo = data.nombreDispo;
        return c;
    }

    @DELETE
    @Path("{id}")
    @Transactional
    public Response delete(@PathParam("id") Long id) {
        if (!Chambre.deleteById(id)) throw new NotFoundException("Chambre introuvable");
        return Response.noContent().build();
    }

    // Opérations métier
    @POST
    @Path("{id}/reserver")
    @Transactional
    public Chambre reserver(@PathParam("id") Long id) {
        Chambre c = get(id);
        if (c.nombreDispo <= 0) throw new BadRequestException("Plus de chambre disponible");
        c.nombreDispo--;
        return c;
    }

    @POST
    @Path("{id}/liberer")
    @Transactional
    public Chambre liberer(@PathParam("id") Long id) {
        Chambre c = get(id);
        c.nombreDispo++;
        return c;
    }
}

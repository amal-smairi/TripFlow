package enit.hotel.api;

import java.net.URI;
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
import javax.ws.rs.core.Response;

import enit.hotel.domain.Chambre;
import enit.hotel.exceptions.EntityAlreadyExistsException;
import enit.hotel.exceptions.EntityNotFoundException;
import enit.hotel.exceptions.InvalidOperationException;
import enit.hotel.service.ChambreService;

/**
 * Version 2 de l'API des chambres (meme principe que VolResourceV2) :
 * on utilise le meme ChambreService que la version 1, mais chaque methode retourne
 * une Response avec un code HTTP explicite au lieu de laisser les ExceptionMapper agir.
 *
 *   GET     /api/v2/chambres             -> 200 OK + liste
 *   GET     /api/v2/chambres/{id}        -> 200 OK ou 404 NOT FOUND
 *   POST    /api/v2/chambres             -> 201 CREATED + en-tete Location, ou 400
 *   PUT     /api/v2/chambres             -> 200 OK, 404 ou 400
 *   DELETE  /api/v2/chambres/{id}        -> 204 NO CONTENT
 *   POST    /api/v2/chambres/{id}/reserver -> 200 OK, 404, ou 400 si plus de chambre disponible
 *   POST    /api/v2/chambres/{id}/liberer  -> 200 OK, 404 ou 400
 */
@Path("/api/v2/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChambreResourceV2 {

    @Inject
    ChambreService service;

    @GET
    public Response findAll() {
        List<Chambre> chambres = service.findAll();
        return Response.ok(chambres).build();
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        try {
            Chambre chambre = service.findById(id);
            return Response.ok(chambre).build();
        } catch (EntityNotFoundException e) {
            return erreur(Response.Status.NOT_FOUND, e);
        }
    }

    @POST
    public Response create(Chambre chambre) {
        try {
            Chambre created = service.create(chambre);
            return Response.created(URI.create("/api/v2/chambres/" + created.getId()))
                    .entity(created).build();
        } catch (EntityAlreadyExistsException | InvalidOperationException e) {
            return erreur(Response.Status.BAD_REQUEST, e);
        }
    }

    @PUT
    public Response update(Chambre chambre) {
        try {
            Chambre updated = service.update(chambre);
            return Response.status(Response.Status.OK).entity(updated).build();
        } catch (EntityNotFoundException e) {
            return erreur(Response.Status.NOT_FOUND, e);
        } catch (InvalidOperationException e) {
            return erreur(Response.Status.BAD_REQUEST, e);
        }
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") UUID id) {
        service.remove(id);
        return Response.noContent().build();
    }

    @POST
    @Path("/{id}/reserver")
    public Response reserver(@PathParam("id") UUID id) {
        try {
            return Response.ok(service.reserver(id)).build();
        } catch (EntityNotFoundException e) {
            return erreur(Response.Status.NOT_FOUND, e);
        } catch (InvalidOperationException e) {
            return erreur(Response.Status.BAD_REQUEST, e);
        }
    }

    @POST
    @Path("/{id}/liberer")
    public Response liberer(@PathParam("id") UUID id) {
        try {
            return Response.ok(service.liberer(id)).build();
        } catch (EntityNotFoundException e) {
            return erreur(Response.Status.NOT_FOUND, e);
        } catch (InvalidOperationException e) {
            return erreur(Response.Status.BAD_REQUEST, e);
        }
    }

    /** Reponse d'erreur : code HTTP + message en texte brut. */
    private Response erreur(Response.Status status, Exception e) {
        return Response.status(status).entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}

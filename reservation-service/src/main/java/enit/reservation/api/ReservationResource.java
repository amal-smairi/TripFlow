package enit.reservation.api;

import enit.reservation.domain.Reservation;
import enit.reservation.repository.ReservationRepository;
import io.quarkus.security.identity.SecurityIdentity;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import javax.annotation.security.RolesAllowed;
import javax.inject.Inject;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;

@Path("/api/reservations")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({ "CLIENT", "ADMIN" })
@SecurityRequirement(name = "SecurityScheme")
public class ReservationResource {

    @Inject
    ReservationRepository repo;
    @Inject
    SecurityIdentity identite;
    @Inject
    JsonWebToken jwt;

    @GET
    public List<Reservation> findAll() {
        return estAdmin() ? repo.findAll() : repo.findByClient(clientId());
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        Reservation r = repo.findById(id);
        if (r == null) {
            return erreur(Response.Status.NOT_FOUND, "reservation introuvable");
        }
        if (!estAdmin() && !clientId().equals(r.getClientId())) {
            return erreur(Response.Status.FORBIDDEN, "cette reservation n'appartient pas au client");
        }
        return Response.ok(r).build();
    }

    /** 202 Accepted : la saga s'execute en arriere-plan, suivre l'en-tete Location. */
    @POST
    @RolesAllowed("CLIENT")
    public Response create(DemandeReservation d, @HeaderParam("Idempotency-Key") String cle) {
        if (d == null || d.compteId == null || d.chambreId == null || d.volId == null
                || d.montant == null || d.montant.signum() <= 0) {
            return erreur(Response.Status.BAD_REQUEST,
                    "compteId, chambreId, volId et montant > 0 sont obligatoires");
        }
        if (cle != null) {
            Reservation existante = repo.findByCle(cle);
            if (existante != null) {
                boolean meme = clientId().equals(existante.getClientId())
                        && existante.getCompteId().equals(d.compteId)
                        && existante.getChambreId().equals(d.chambreId)
                        && existante.getVolId().equals(d.volId)
                        && existante.getMontant().compareTo(d.montant) == 0;
                if (!meme) {
                    return erreur(Response.Status.CONFLICT, "Idempotency-Key deja utilisee pour une autre demande");
                }
                return accepte(existante);
            }
        }
        Reservation r = new Reservation();
        r.setId(UUID.randomUUID());
        r.setClientId(clientId());
        r.setCompteId(d.compteId);
        r.setChambreId(d.chambreId);
        r.setVolId(d.volId);
        r.setMontant(d.montant);
        r.setIdempotenceCle(cle);
        repo.insert(r);
        return accepte(r);
    }

    private boolean estAdmin() {
        return identite.hasRole("ADMIN");
    }

    private UUID clientId() {
        return UUID.fromString(jwt.getSubject());
    }

    private Response accepte(Reservation r) {
        return Response.accepted(r).location(URI.create("/api/reservations/" + r.getId())).build();
    }

    private Response erreur(Response.Status status, String message) {
        return Response.status(status).entity(message).type(MediaType.TEXT_PLAIN).build();
    }
}

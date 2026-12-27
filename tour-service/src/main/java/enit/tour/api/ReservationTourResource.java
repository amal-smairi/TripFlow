package enit.tour.api;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import javax.annotation.security.RolesAllowed;
import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;

import enit.tour.domain.CauseEchec;
import enit.tour.domain.ReservationTour;
import enit.tour.domain.StatutTour;
import enit.tour.exceptions.ConflitException;
import enit.tour.exceptions.EntityNotFoundException;
import enit.tour.service.OrchestrateurTour;
import io.quarkus.security.identity.SecurityIdentity;

@Path("/api/v1/tours")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({ "CLIENT", "ADMIN" })
@SecurityRequirement(name = "SecurityScheme")
public class ReservationTourResource {

    @Inject
    OrchestrateurTour orchestrateur;
    @Inject
    SecurityIdentity identite;
    @Inject
    JsonWebToken jwt;

    @GET
    public List<ReservationTour> findAll() {
        return estAdmin() ? orchestrateur.findAll() : orchestrateur.findByClient(clientId());
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        try {
            ReservationTour r = orchestrateur.findById(id);
            return autorise(r) ? Response.ok(r).build() : interdit();
        } catch (EntityNotFoundException e) {
            return erreur(404, e.getMessage());
        }
    }

    /** Reserve aux clients : la reservation et le compte appartiennent a celui qui reserve. */
    @POST
    @RolesAllowed("CLIENT")
    public Response reserver(@HeaderParam("Idempotency-Key") String cle, DemandeReservation d) {
        if (d == null || d.getVolId() == null || d.getChambreId() == null || d.getCompteId() == null) {
            return erreur(400, "volId, chambreId et compteId sont obligatoires");
        }
        if (d.getMontant() == null || d.getMontant().signum() <= 0) {
            return erreur(400, "le montant doit etre strictement positif");
        }
        if (cle != null && (cle.isBlank() || cle.length() > 100)) {
            return erreur(400, "Idempotency-Key invalide (1 a 100 caracteres)");
        }
        try {
            ReservationTour existante = deja(cle, d);
            if (existante != null) {
                return repondre(existante, false);
            }
            try {
                return repondre(orchestrateur.reserver(cle, clientId(), d.getVolId(), d.getChambreId(),
                        d.getCompteId(), d.getMontant()), true);
            } catch (RuntimeException e) {
                // deux requetes simultanees avec la meme cle : la contrainte unique bloque la 2e
                existante = deja(cle, d);
                if (existante == null) {
                    throw e;
                }
                return repondre(existante, false);
            }
        } catch (ConflitException e) {
            return erreur(409, e.getMessage());
        }
    }

    @POST
    @Path("/{id}/annuler")
    public Response annuler(@PathParam("id") UUID id) {
        try {
            if (!autorise(orchestrateur.findById(id))) {
                return interdit();
            }
            ReservationTour r = orchestrateur.annuler(id);
            // 202 : l'annulation est acceptee mais n'est pas encore terminee
            return Response.status(r.getStatut() == StatutTour.ANNULEE ? 200 : 202).entity(r).build();
        } catch (EntityNotFoundException e) {
            return erreur(404, e.getMessage());
        } catch (ConflitException e) {
            return erreur(409, e.getMessage());
        }
    }

    private ReservationTour deja(String cle, DemandeReservation d) throws ConflitException {
        return orchestrateur.dejaTraitee(cle, clientId(), d.getVolId(), d.getChambreId(), d.getCompteId(),
                d.getMontant());
    }

    private Response repondre(ReservationTour r, boolean nouvelle) {
        URI adresse = URI.create("/api/v1/tours/" + r.getId());
        return Response.status(code(r, nouvelle)).location(adresse).entity(r).build();
    }

    static int code(ReservationTour r, boolean nouvelle) {
        if (r.getStatut() == StatutTour.EN_COURS) {
            return 202;
        }
        if (r.getCauseEchec() == null) {
            return nouvelle ? 201 : 200;
        }
        if (r.getCauseEchec() == CauseEchec.REFUS_METIER) {
            return 409;
        }
        return r.getCauseEchec() == CauseEchec.SERVICE_INDISPONIBLE ? 503 : 504;
    }

    private boolean estAdmin() {
        return identite.hasRole("ADMIN");
    }

    private UUID clientId() {
        return UUID.fromString(jwt.getSubject());
    }

    private boolean autorise(ReservationTour r) {
        return estAdmin() || clientId().equals(r.getClientId());
    }

    private Response interdit() {
        return erreur(403, "cette reservation n'appartient pas au client");
    }

    private Response erreur(int code, String message) {
        return Response.status(code).entity(message).type(MediaType.TEXT_PLAIN).build();
    }
}

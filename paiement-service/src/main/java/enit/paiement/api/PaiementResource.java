package enit.paiement.api;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.annotation.security.RolesAllowed;
import javax.inject.Inject;
import javax.ws.rs.Consumes;

import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.POST;

import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import enit.paiement.api.dto.*;
import enit.paiement.domain.Paiement;
import enit.paiement.domain.Remboursement;
import enit.paiement.exceptions.*;

import enit.paiement.service.AnnulationService;
import enit.paiement.service.PaiementService;
import enit.paiement.service.RemboursementService;
import enit.paiement.service.Resultat;

@Path("/api/paiements")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Paiements", description = "Creation et suivi des paiements")
@RolesAllowed("ADMIN") // sauf consultation par le proprietaire du compte et appels de la saga
@SecurityRequirement(name = "SecurityScheme")
public class PaiementResource {

    @Inject
    PaiementService service;
    @Inject
    RemboursementService remboursements;
    @Inject
    AnnulationService annulations;
    @Inject
    Acces acces;

    @POST
    @RolesAllowed("SERVICE")
    @Operation(summary = "Creer un paiement", description = "Idempotency-Key obligatoire. "
            + "201 a la creation (statut REFUSE si le solde est insuffisant), 200 si la requete est rejouee, "
            + "409 si la reservation a deja un paiement actif.")
    public Response payer(@HeaderParam("Idempotency-Key") String cle, PaiementRequest d)
            throws EntityNotFoundException, InvalidOperationException, ConflitException, AccesRefuseException {
        if (d == null) {
            throw new InvalidOperationException("corps de requete obligatoire");
        }
        Resultat<Paiement> r = service.payer(d.compteId, d.reservationId, d.montant, d.methodePaiement,
                d.description, cle, d.clientId);
        PaiementResponse corps = PaiementResponse.de(r.getValeur());
        return r.isNouveau()
                ? Response.created(URI.create("/api/paiements/" + corps.id)).entity(corps).build()
                : Response.ok(corps).build();
    }

    @GET
    @Operation(summary = "Lister les paiements")
    public List<PaiementResponse> findAll() {
        return convertir(service.findAll());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Operation(summary = "Consulter un paiement")
    public PaiementResponse findById(@PathParam("id") UUID id) throws EntityNotFoundException, AccesRefuseException {
        return PaiementResponse.de(autorise(id));
    }

    @GET
    @Path("/{id}/statut")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Operation(summary = "Consulter le statut d'un paiement")
    public StatutResponse statut(@PathParam("id") UUID id) throws EntityNotFoundException, AccesRefuseException {
        StatutResponse r = new StatutResponse();
        r.id = id;
        r.statut = autorise(id).getStatut();
        return r;
    }

    @GET
    @Path("/compte/{compteId}")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Operation(summary = "Lister les paiements d'un compte")
    public List<PaiementResponse> findByCompte(@PathParam("compteId") UUID compteId)
            throws AccesRefuseException {
        acces.verifierCompte(compteId);
        return convertir(service.findByCompte(compteId));
    }

    @GET
    @Path("/reservation/{reservationId}")
    @Operation(summary = "Lister les paiements d'une reservation")
    public List<PaiementResponse> findByReservation(@PathParam("reservationId") UUID reservationId) {
        return convertir(service.findByReservation(reservationId));
    }

    @POST

    @Path("/reservation/{reservationId}/annulation")
    @RolesAllowed("SERVICE")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Annuler le paiement d'une reservation", description = "Rembourse un paiement REUSSI, "
            + "refuse un virement EN_ATTENTE et bloque tout paiement tardif. Rejouable.")
    public AnnulationResponse annuler(@PathParam("reservationId") UUID reservationId,
            @QueryParam("compteId") UUID compteId)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        return annulations.annuler(reservationId, compteId);
    }

    @POST

    @Path("/{id}/confirmer")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Confirmer un virement EN_ATTENTE")
    public PaiementResponse confirmer(@PathParam("id") UUID id)
            throws EntityNotFoundException, ConflitException {
        return PaiementResponse.de(service.confirmer(id));
    }

    @POST
    @Path("/{id}/refuser")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Refuser un virement EN_ATTENTE")
    public PaiementResponse refuser(@PathParam("id") UUID id)
            throws EntityNotFoundException, ConflitException {
        return PaiementResponse.de(service.refuser(id));
    }

    @POST
    @Path("/{id}/remboursements")
    @Tag(name = "Remboursements")
    @Operation(summary = "Rembourser un paiement", description = "Idempotency-Key obligatoire. "
            + "Sans montant : remboursement total du reste. 201 a la creation, 200 si la requete est rejouee.")
    public Response rembourser(@PathParam("id") UUID id, @HeaderParam("Idempotency-Key") String cle,
            RemboursementRequest d)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        Resultat<Remboursement> r = remboursements.rembourser(id, d == null ? null : d.montant,
                d == null ? null : d.motif, cle);
        RemboursementResponse corps = RemboursementResponse.de(r.getValeur());
        return r.isNouveau()
                ? Response.created(URI.create("/api/remboursements/" + corps.id)).entity(corps).build()
                : Response.ok(corps).build();
    }

    @GET
    @Path("/{id}/remboursements")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Tag(name = "Remboursements")
    @Operation(summary = "Lister les remboursements d'un paiement")
    public List<RemboursementResponse> findByPaiement(@PathParam("id") UUID id)
            throws EntityNotFoundException, AccesRefuseException {
        autorise(id);
        return convertirRemboursements(remboursements.findByPaiement(id));
    }

    @GET
    @Path("/{id}/remboursements/total")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Tag(name = "Remboursements")
    @Operation(summary = "Montant deja rembourse et reste remboursable")
    public TotalRembourseResponse total(@PathParam("id") UUID id)
            throws EntityNotFoundException, AccesRefuseException {
        Paiement p = autorise(id);
        TotalRembourseResponse r = new TotalRembourseResponse();
        r.montantPaye = p.getMontant();
        r.montantRembourse = remboursements.totalRembourse(id);
        // un paiement non abouti n'a rien a rembourser
        boolean abouti = p.getStatut().name().equals("REUSSI") || p.getStatut().name().equals("REMBOURSE");
        r.resteRemboursable = abouti ? r.montantPaye.subtract(r.montantRembourse)
                : java.math.BigDecimal.ZERO;
        return r;
    }

    private Paiement autorise(UUID id) throws EntityNotFoundException, AccesRefuseException {
        Paiement p = service.findById(id);
        acces.verifierCompte(p.getCompteId());
        return p;
    }

    private static List<RemboursementResponse> convertirRemboursements(List<Remboursement> l) {
        return l.stream().map(RemboursementResponse::de).collect(Collectors.toList());
    }

    private static List<PaiementResponse> convertir(List<Paiement> l) {
        return l.stream().map(PaiementResponse::de).collect(Collectors.toList());
    }
}

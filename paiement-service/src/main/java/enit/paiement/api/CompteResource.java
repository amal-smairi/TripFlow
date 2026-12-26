package enit.paiement.api;

import java.math.BigDecimal;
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
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import enit.paiement.api.dto.SoldeResponse;
import enit.paiement.domain.Compte;
import enit.paiement.exceptions.*;
import enit.paiement.service.CompteService;
import javax.ws.rs.HeaderParam;
@Path("/api/comptes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Comptes", description = "Comptes, solde, debit et credit")
public class CompteResource {

    @Inject
    CompteService service;

    @GET
    public List<Compte> findall() {
        return service.findAll();
    }

    @GET
    @Path("/{id}")
    public Compte findById(@PathParam("id") UUID id) throws EntityNotFoundException {
        return service.findById(id);
    }

    @GET
    @Path("/numero/{numero}")
    public Compte findByNumero(@PathParam("numero") String numero) throws EntityNotFoundException {
        return service.findByNumero(numero);
    }

    @POST
    public Compte create(Compte x) throws EntityAlreadyExistsException, InvalidOperationException {
        return service.create(x);
    }

    @PUT
    public Compte update(Compte x) throws EntityNotFoundException, InvalidOperationException {
        return service.update(x);
    }

    @DELETE
    @Path("/{id}")
    public void delete(@PathParam("id") UUID id) {
        service.remove(id);
    }

    @POST
    @Path("/{id}/crediter")
    @Operation(summary = "Crediter le compte", description = "En-tete Idempotency-Key facultatif : "
            + "renvoyer la meme cle n'execute pas l'operation une 2e fois.")
    public Compte crediter(@PathParam("id") UUID id, @QueryParam("montant") BigDecimal montant,
            @HeaderParam("Idempotency-Key") String cle)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        return service.crediter(id, montant, cle);
    }

    @POST
    @Path("/{id}/debiter")
    @Operation(summary = "Debiter le compte", description = "En-tete Idempotency-Key facultatif : "
            + "renvoyer la meme cle n'execute pas l'operation une 2e fois.")
    public Compte debiter(@PathParam("id") UUID id, @QueryParam("montant") BigDecimal montant,
            @HeaderParam("Idempotency-Key") String cle)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        return service.debiter(id, montant, cle);
    }

    @GET
    @Path("/{id}/solde")
    @Operation(summary = "Verifier le solde disponible pour un montant")
    public SoldeResponse solde(@PathParam("id") UUID id, @QueryParam("montant") BigDecimal montant)
            throws EntityNotFoundException {
        SoldeResponse r = new SoldeResponse();
        r.solde = service.findById(id).getSolde();
        r.montant = montant;
        r.suffisant = montant != null && montant.signum() > 0 && r.solde.compareTo(montant) >= 0;
        return r;
    }


}

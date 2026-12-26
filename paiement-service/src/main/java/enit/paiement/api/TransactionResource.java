package enit.paiement.api;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.annotation.security.RolesAllowed;
import javax.inject.Inject;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import enit.paiement.api.dto.TransactionResponse;
import enit.paiement.exceptions.AccesRefuseException;
import enit.paiement.exceptions.EntityNotFoundException;
import enit.paiement.service.TransactionService;

@Path("/api/transactions")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Transactions", description = "Historique des operations financieres")
@RolesAllowed("ADMIN")
@SecurityRequirement(name = "SecurityScheme")
public class TransactionResource {

    @Inject
    TransactionService service;
    @Inject
    Acces acces;

    @GET
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @Operation(summary = "Lister les transactions, filtrables par compteId et paiementId",
            description = "compteId est obligatoire pour un client.")
    public List<TransactionResponse> rechercher(@QueryParam("compteId") UUID compteId,
            @QueryParam("paiementId") UUID paiementId) throws AccesRefuseException {
        acces.verifierCompte(compteId);
        return service.rechercher(compteId, paiementId).stream()
                .map(TransactionResponse::de).collect(Collectors.toList());
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Consulter une transaction")
    public TransactionResponse findById(@PathParam("id") UUID id) throws EntityNotFoundException {
        return TransactionResponse.de(service.findById(id));
    }
}

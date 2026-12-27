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
import javax.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import enit.paiement.api.dto.*;
import enit.paiement.domain.Remboursement;
import enit.paiement.exceptions.*;
import enit.paiement.service.RemboursementService;

@Path("/api/remboursements")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Remboursements", description = "Remboursements totaux et partiels")
@RolesAllowed("ADMIN")
@SecurityRequirement(name = "SecurityScheme")
public class RemboursementResource {

    @Inject
    RemboursementService service;

    @GET
    @Operation(summary = "Lister les remboursements")
    public List<RemboursementResponse> findAll() {
        return convertir(service.findAll());
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Consulter un remboursement")
    public RemboursementResponse findById(@PathParam("id") UUID id) throws EntityNotFoundException {
        return RemboursementResponse.de(service.findById(id));
    }

    private static List<RemboursementResponse> convertir(List<Remboursement> l) {
        return l.stream().map(RemboursementResponse::de).collect(Collectors.toList());
    }
}

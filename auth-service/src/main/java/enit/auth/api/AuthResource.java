package enit.auth.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.security.PermitAll;
import javax.annotation.security.RolesAllowed;
import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jwk.RsaJsonWebKey;

import enit.auth.api.dto.*;
import enit.auth.domain.Utilisateur;
import enit.auth.exceptions.*;
import enit.auth.repository.UtilisateurRepository;
import enit.auth.service.AuthService;
import enit.auth.service.MotDePasseOublie;
import enit.auth.service.ProtectionConnexion;
import enit.auth.service.Secrets;
import io.vertx.core.http.HttpServerRequest;

@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Authentification", description = "Inscription, connexion et jetons JWT")
public class AuthResource {

    @Inject
    AuthService service;
    @Inject
    UtilisateurRepository utilisateurs;
    @Inject
    Secrets secrets;
    @Inject
    ProtectionConnexion protection;
    @Inject
    MotDePasseOublie oubli;
    @Context
    HttpServerRequest requete;
    @Inject
    JsonWebToken jwt;

    @POST
    @Path("/register")
    @PermitAll
    @Operation(summary = "Inscrire un client", description = "Le role est toujours CLIENT. "
            + "Mot de passe : 8 caracteres au moins.")
    @APIResponse(responseCode = "201", description = "Client cree",
            content = @Content(schema = @Schema(implementation = UtilisateurResponse.class)))
    @APIResponse(responseCode = "400", description = "Email ou mot de passe invalide")
    @APIResponse(responseCode = "409", description = "Email deja utilise")
    public Response inscrire(Identifiants d) throws InvalidOperationException, ConflitException {
        exiger(d);
        return Response.status(Response.Status.CREATED)
                .entity(UtilisateurResponse.de(service.inscrire(d.email, d.motDePasse))).build();
    }

    @POST
    @Path("/login")
    @PermitAll
    @Operation(summary = "Se connecter", description = "Copier accessToken dans Authorize pour appeler les "
            + "autres operations.")
    @APIResponse(responseCode = "200", description = "Jetons",
            content = @Content(schema = @Schema(implementation = JetonsResponse.class)))
    @APIResponse(responseCode = "400", description = "Corps absent")
    @APIResponse(responseCode = "401", description = "Email ou mot de passe incorrect")
    @APIResponse(responseCode = "429", description = "Trop d'essais rates : attendre Retry-After secondes")
    public Response connecter(Identifiants d)
            throws InvalidOperationException, AuthentificationException, TropDEssaisException {
        exiger(d);
        protection.essayer("connexion", d.email, ip());
        JetonsResponse r = service.connecter(d.email, d.motDePasse);
        protection.reussi("connexion", d.email, ip());
        return jetons(r);
    }

    @POST
    @Path("/refresh")
    @PermitAll
    @Operation(summary = "Renouveler les jetons", description = "Un refreshToken ne sert qu'une fois : "
            + "le presenter a nouveau ferme la session.")
    @APIResponse(responseCode = "200", description = "Nouveaux jetons",
            content = @Content(schema = @Schema(implementation = JetonsResponse.class)))
    @APIResponse(responseCode = "400", description = "Corps absent")
    @APIResponse(responseCode = "401", description = "Session expiree ou invalide")
    public Response rafraichir(DemandeRafraichissement d)
            throws InvalidOperationException, AuthentificationException {
        exiger(d);
        return jetons(service.rafraichir(d.refreshToken));
    }

    @POST
    @Path("/logout")
    @PermitAll
    @Operation(summary = "Se deconnecter", description = "Ferme la session. Un accessToken deja emis reste "
            + "valable jusqu'a son expiration.")
    @APIResponse(responseCode = "204", description = "Session fermee")
    @APIResponse(responseCode = "400", description = "Corps absent")
    public Response deconnecter(DemandeRafraichissement d) throws InvalidOperationException {
        exiger(d);
        service.deconnecter(d.refreshToken);
        return Response.noContent().build();
    }

    @POST
    @Path("/forgot-password")
    @PermitAll
    @Operation(summary = "Demander un code pour changer de mot de passe", description = "Le code est envoye "
            + "par email. La reponse est la meme si l'email est inconnu.")
    @APIResponse(responseCode = "202", description = "Demande recue")
    @APIResponse(responseCode = "400", description = "Corps absent")
    @APIResponse(responseCode = "429", description = "Trop de demandes : attendre Retry-After secondes")
    public Response oublier(DemandeOubli d) throws InvalidOperationException, TropDEssaisException {
        exiger(d);
        protection.essayer("oubli", d.email, ip());
        oubli.demander(d.email);
        return Response.accepted().build();
    }

    @POST
    @Path("/reset-password")
    @PermitAll
    @Operation(summary = "Choisir un nouveau mot de passe", description = "Avec le code recu par email, valable "
            + "30 minutes et une seule fois. Toutes les sessions ouvertes sont fermees.")
    @APIResponse(responseCode = "204", description = "Mot de passe change")
    @APIResponse(responseCode = "400", description = "Code invalide ou expire, ou mot de passe refuse")
    public Response reinitialiser(DemandeReinitialisation d) throws InvalidOperationException {
        exiger(d);
        service.reinitialiser(d.code, d.motDePasse);
        return Response.noContent().build();
    }

    @GET
    @Path("/me")
    @RolesAllowed({ "CLIENT", "ADMIN" })
    @SecurityRequirement(name = "SecurityScheme")
    @Operation(summary = "Lire l'utilisateur connecte")
    @APIResponse(responseCode = "200", description = "Utilisateur",
            content = @Content(schema = @Schema(implementation = UtilisateurResponse.class)))
    @APIResponse(responseCode = "401", description = "Jeton absent, expire ou invalide")
    @APIResponse(responseCode = "403", description = "Jeton de service")
    public UtilisateurResponse moi() throws AuthentificationException {
        Utilisateur u = utilisateurs.find(UUID.fromString(jwt.getSubject()));
        if (u == null) {
            throw new AuthentificationException("utilisateur inconnu");
        }
        return UtilisateurResponse.de(u);
    }

    @POST
    @Path("/service-token")
    @PermitAll
    @Operation(summary = "Obtenir un jeton SERVICE", description = "Reserve aux microservices de TripFlow.")
    @APIResponse(responseCode = "200", description = "Jeton, sans refreshToken",
            content = @Content(schema = @Schema(implementation = JetonsResponse.class)))
    @APIResponse(responseCode = "400", description = "Corps absent")
    @APIResponse(responseCode = "401", description = "Service ou secret incorrect")
    public Response jetonService(DemandeJetonService d)
            throws InvalidOperationException, AuthentificationException {
        exiger(d);
        return jetons(service.jetonService(d.service, d.secret));
    }

    @GET
    @Path("/jwks")
    @PermitAll
    @Operation(summary = "Cle publique de verification des jetons (format JWKS)")
    public Map<String, List<Map<String, Object>>> cles() {
        RsaJsonWebKey cle = new RsaJsonWebKey((java.security.interfaces.RSAPublicKey) secrets.getClePublique());
        cle.setKeyId(secrets.getCleId());
        cle.setAlgorithm("RS256");
        cle.setUse("sig");
        return Map.of("keys", List.of(cle.toParams(JsonWebKey.OutputControlLevel.PUBLIC_ONLY)));
    }

    /** Adresse de la connexion ; un en-tete X-Forwarded-For serait choisi par l'appelant. */
    private String ip() {
        return requete.remoteAddress().host();
    }

    /** Les jetons ne doivent etre gardes par aucun cache. */
    private static Response jetons(JetonsResponse r) {
        CacheControl c = new CacheControl();
        c.setNoStore(true);
        return Response.ok(r).cacheControl(c).build();
    }

    private static void exiger(Object corps) throws InvalidOperationException {
        if (corps == null) {
            throw new InvalidOperationException("corps de requete obligatoire");
        }
    }
}

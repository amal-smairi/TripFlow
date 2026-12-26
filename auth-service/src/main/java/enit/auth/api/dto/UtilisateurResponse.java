package enit.auth.api.dto;

import java.util.UUID;

import enit.auth.domain.Role;
import enit.auth.domain.Utilisateur;

public class UtilisateurResponse {
    public UUID id;
    public String email;
    public Role role;

    public static UtilisateurResponse de(Utilisateur u) {
        UtilisateurResponse r = new UtilisateurResponse();
        r.id = u.getId();
        r.email = u.getEmail();
        r.role = u.getRole();
        return r;
    }
}

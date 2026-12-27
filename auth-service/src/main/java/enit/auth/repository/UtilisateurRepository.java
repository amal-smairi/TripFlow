package enit.auth.repository;

import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;

import enit.auth.domain.Role;
import enit.auth.domain.Utilisateur;

@ApplicationScoped
public class UtilisateurRepository {

    @Inject
    EntityManager em;

    public Utilisateur find(UUID id) {
        return em.find(Utilisateur.class, id);
    }

    /**
     * Connexion, renouvellement, deconnexion et changement de mot de passe d'un meme utilisateur passent
     * l'un apres l'autre : aucune session ne peut etre ouverte pendant que le mot de passe change.
     */
    public Utilisateur verrouiller(UUID id) {
        Utilisateur u = em.find(Utilisateur.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (u != null) {
            em.refresh(u);
        }
        return u;
    }

    public Utilisateur findByEmail(String email) {
        return em.createQuery("from Utilisateur where email = :e", Utilisateur.class)
                .setParameter("e", email).getResultStream().findFirst().orElse(null);
    }

    public boolean existe(Role role) {
        return em.createQuery("select count(u) from Utilisateur u where u.role = :r", Long.class)
                .setParameter("r", role).getSingleResult() > 0;
    }

    /** Ecrit tout de suite, pour detecter ici un email deja pris. */
    public void persist(Utilisateur u) {
        em.persist(u);
        em.flush();
    }
}

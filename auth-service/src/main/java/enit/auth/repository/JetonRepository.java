package enit.auth.repository;

import java.time.Instant;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;

import enit.auth.domain.JetonRafraichissement;
import enit.auth.domain.JetonReinitialisation;

@ApplicationScoped
public class JetonRepository {

    @Inject
    EntityManager em;

    public JetonRafraichissement find(String empreinte) {
        return em.find(JetonRafraichissement.class, empreinte);
    }

    /** Relit le jeton, une fois son utilisateur verrouille. */
    public void relire(JetonRafraichissement j) {
        em.refresh(j);
    }

    public void persist(JetonRafraichissement j) {
        em.persist(j);
    }

    public void revoquerSession(UUID sessionId) {
        em.createQuery("update JetonRafraichissement set revoque = true where sessionId = :s")
                .setParameter("s", sessionId).executeUpdate();
    }

    public void revoquerUtilisateur(UUID utilisateurId) {
        em.createQuery("update JetonRafraichissement set revoque = true where utilisateurId = :u")
                .setParameter("u", utilisateurId).executeUpdate();
    }

    /** Remplace le code precedent de cet utilisateur. */
    public void enregistrer(JetonReinitialisation j) {
        em.merge(j);
    }

    public JetonReinitialisation findReinitialisation(String empreinte) {
        return em.createQuery("from JetonReinitialisation where empreinte = :e", JetonReinitialisation.class)
                .setParameter("e", empreinte).getResultStream().findFirst().orElse(null);
    }

    /** Vrai pour un seul appelant : le code ne sert qu'une fois. */
    public boolean consommer(JetonReinitialisation j) {
        return em.createQuery("delete from JetonReinitialisation where empreinte = :e")
                .setParameter("e", j.getEmpreinte()).executeUpdate() == 1;
    }

    public void supprimerExpires() {
        em.createQuery("delete from JetonRafraichissement where expireLe < :m")
                .setParameter("m", Instant.now()).executeUpdate();
    }
}

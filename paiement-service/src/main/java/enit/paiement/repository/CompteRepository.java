package enit.paiement.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;

import enit.paiement.domain.Compte;

@ApplicationScoped
public class CompteRepository {

    @Inject
    EntityManager em;

    public List<Compte> findAll() {
        return em.createQuery("select c from Compte c", Compte.class).getResultList();
    }

    public List<Compte> findByProprietaire(UUID proprietaireId) {
        return em.createQuery("select c from Compte c where c.proprietaireId = :p", Compte.class)
                .setParameter("p", proprietaireId).getResultList();
    }

    public Compte find(UUID id) {
        return em.find(Compte.class, id);
    }

    /**
     * SELECT ... FOR UPDATE : les autres operations sur ce compte attendent la fin de la
     * transaction. A appeler avant toute autre lecture du compte, pour lire un solde a jour.
     */
    public Compte verrouiller(UUID id) {
        return em.find(Compte.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public List<Compte> findByNumero(String numero) {
        return em.createQuery("select c from Compte c where c.numero = :n", Compte.class)
                .setParameter("n", numero).getResultList();
    }

    public void persist(Compte x) {
        em.persist(x);
    }

    public void remove(Compte x) {
        em.remove(x);
    }
}

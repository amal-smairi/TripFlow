package enit.paiement.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;

import enit.paiement.domain.Transaction;

@ApplicationScoped
public class TransactionRepository {

    @Inject
    EntityManager em;

    public Transaction find(UUID id) {
        return em.find(Transaction.class, id);
    }

    public void persist(Transaction t) {
        em.persist(t);
    }

    /** Les filtres null sont ignores. */
    public List<Transaction> rechercher(UUID compteId, UUID paiementId) {
        String jpql = "select t from Transaction t where 1 = 1"
                + (compteId == null ? "" : " and t.compteId = :c")
                + (paiementId == null ? "" : " and t.paiementId = :p")
                + " order by t.dateTransaction";
        TypedQuery<Transaction> q = em.createQuery(jpql, Transaction.class);
        if (compteId != null) {
            q.setParameter("c", compteId);
        }
        if (paiementId != null) {
            q.setParameter("p", paiementId);
        }
        return q.getResultList();
    }
}

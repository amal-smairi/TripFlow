package enit.paiement.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;

import enit.paiement.domain.Remboursement;
import enit.paiement.domain.StatutRemboursement;

@ApplicationScoped
public class RemboursementRepository {

    @Inject
    EntityManager em;

    public Remboursement find(UUID id) {
        return em.find(Remboursement.class, id);
    }

    public void persist(Remboursement r) {
        em.persist(r);
    }

    public List<Remboursement> findAll() {
        return em.createQuery("select r from Remboursement r order by r.dateRemboursement", Remboursement.class)
                .getResultList();
    }

    public List<Remboursement> findByPaiement(UUID paiementId) {
        return em.createQuery("select r from Remboursement r where r.paiementId = :p order by r.dateRemboursement",
                Remboursement.class).setParameter("p", paiementId).getResultList();
    }

    public BigDecimal totalRembourse(UUID paiementId) {
        return findByPaiement(paiementId).stream()
                .filter(r -> r.getStatut() == StatutRemboursement.REUSSI)
                .map(Remboursement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

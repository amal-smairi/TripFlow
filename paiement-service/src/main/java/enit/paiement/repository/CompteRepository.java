package enit.paiement.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.Transactional;

import enit.paiement.domain.Compte;
import enit.paiement.exceptions.*;

@ApplicationScoped
public class CompteRepository {

    @Inject
    EntityManager em;

    public List<Compte> findAll() {
        return em.createQuery("from Compte", Compte.class).getResultList();
    }

    public Compte findById(UUID id) throws EntityNotFoundException {
        Compte x = em.find(Compte.class, id);
        if (x != null) {
            return x;
        }
        throw new EntityNotFoundException("compte introuvable");
    }

    public Compte findByNumero(String numero) throws EntityNotFoundException {
        List<Compte> l = em.createQuery("from Compte where numero = :n", Compte.class)
                .setParameter("n", numero).getResultList();
        if (l.isEmpty()) {
            throw new EntityNotFoundException("compte introuvable");
        }
        return l.get(0);
    }

    private boolean numeroExiste(String numero, UUID sauf) {
        List<Compte> l = em.createQuery("from Compte where numero = :n", Compte.class)
                .setParameter("n", numero).getResultList();
        return l.stream().anyMatch(c -> !c.getId().equals(sauf));
    }

    @Transactional
    public Compte insert(Compte x) throws EntityAlreadyExistsException, InvalidOperationException {
        if (x.getId() != null) {
            throw new EntityAlreadyExistsException("l'id est genere par le serveur : ne pas l'envoyer");
        }
        if (x.getNumero() == null || x.getNumero().trim().isEmpty()) {
            throw new InvalidOperationException("le numero de compte est obligatoire");
        }
        if (x.getSolde() == null) {
            x.setSolde(BigDecimal.ZERO);
        }
        if (x.getSolde().signum() < 0) {
            throw new InvalidOperationException("le solde initial ne peut pas etre negatif");
        }
        if (numeroExiste(x.getNumero(), null)) {
            throw new EntityAlreadyExistsException("un compte avec ce numero existe deja");
        }
        x.setId(UUID.randomUUID());
        em.persist(x);
        return x;
    }

    @Transactional
    public Compte update(Compte x) throws EntityNotFoundException, InvalidOperationException {
        if (x.getId() == null || em.find(Compte.class, x.getId()) == null) {
            throw new EntityNotFoundException("compte introuvable");
        }
        if (x.getNumero() == null || x.getNumero().trim().isEmpty()) {
            throw new InvalidOperationException("le numero de compte est obligatoire");
        }
        if (x.getSolde() == null || x.getSolde().signum() < 0) {
            throw new InvalidOperationException("le solde ne peut pas etre negatif");
        }
        if (numeroExiste(x.getNumero(), x.getId())) {
            throw new InvalidOperationException("un autre compte utilise deja ce numero");
        }
        return em.merge(x);
    }

    @Transactional
    public void delete(UUID id) {
        Compte x = em.find(Compte.class, id);
        if (x != null) {
            em.remove(x);
        }
    }

}

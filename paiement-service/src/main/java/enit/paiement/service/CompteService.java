package enit.paiement.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.paiement.domain.Compte;
import enit.paiement.exceptions.*;
import enit.paiement.repository.CompteRepository;

@ApplicationScoped
public class CompteService {

    @Inject
    CompteRepository repo;

    public List<Compte> findAll() {
        return repo.findAll();
    }

    public Compte findById(UUID id) throws EntityNotFoundException {
        return repo.findById(id);
    }

    public Compte findByNumero(String numero) throws EntityNotFoundException {
        return repo.findByNumero(numero);
    }

    public Compte create(Compte x) throws EntityAlreadyExistsException, InvalidOperationException {
        return repo.insert(x);
    }

    public Compte update(Compte x) throws EntityNotFoundException, InvalidOperationException {
        return repo.update(x);
    }

    public void remove(UUID id) {
        repo.delete(id);
    }

    public Compte crediter(UUID id, BigDecimal montant)
            throws EntityNotFoundException, InvalidOperationException {
        verifierMontant(montant);
        Compte c = repo.findById(id);
        c.setSolde(c.getSolde().add(montant));
        return repo.update(c);
    }

    public Compte debiter(UUID id, BigDecimal montant)
            throws EntityNotFoundException, InvalidOperationException {
        verifierMontant(montant);
        Compte c = repo.findById(id);
        if (c.getSolde().compareTo(montant) < 0) {
            throw new InvalidOperationException("solde insuffisant");
        }
        c.setSolde(c.getSolde().subtract(montant));
        return repo.update(c);
    }

    private void verifierMontant(BigDecimal montant) throws InvalidOperationException {
        if (montant == null || montant.signum() <= 0) {
            throw new InvalidOperationException("le montant doit etre strictement positif");
        }
    }

}

package enit.paiement.service;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.paiement.domain.Transaction;
import enit.paiement.exceptions.EntityNotFoundException;
import enit.paiement.repository.TransactionRepository;

@ApplicationScoped
public class TransactionService {

    @Inject
    TransactionRepository repo;

    public Transaction findById(UUID id) throws EntityNotFoundException {
        Transaction t = repo.find(id);
        if (t == null) {
            throw new EntityNotFoundException("transaction introuvable");
        }
        return t;
    }

    public List<Transaction> rechercher(UUID compteId, UUID paiementId) {
        return repo.rechercher(compteId, paiementId);
    }
}

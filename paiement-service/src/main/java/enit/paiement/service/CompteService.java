package enit.paiement.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.transaction.Transactional;

import enit.paiement.domain.Compte;
import enit.paiement.domain.StatutTransaction;
import enit.paiement.domain.Transaction;
import enit.paiement.domain.TypeTransaction;
import enit.paiement.exceptions.*;
import enit.paiement.repository.CompteRepository;
import enit.paiement.repository.TransactionRepository;

/** Toute variation d'un solde passe par ici et laisse une Transaction. */
@ApplicationScoped
public class CompteService {

    @Inject
    CompteRepository repo;
    @Inject
    TransactionRepository transactions;
    @Inject
    IdempotenceService idempotence;

    public List<Compte> findAll() {
        return repo.findAll();
    }

    public List<Compte> findByProprietaire(UUID proprietaireId) {
        return repo.findByProprietaire(proprietaireId);
    }

    public Compte findById(UUID id) throws EntityNotFoundException {
        return exiger(repo.find(id));
    }

    public Compte findByNumero(String numero) throws EntityNotFoundException {
        List<Compte> l = repo.findByNumero(numero);
        return exiger(l.isEmpty() ? null : l.get(0));
    }

    @Transactional(rollbackOn = Exception.class)
    public Compte create(Compte x) throws EntityAlreadyExistsException, InvalidOperationException {
        if (x.getId() != null) {
            throw new EntityAlreadyExistsException("l'id est genere par le serveur : ne pas l'envoyer");
        }
        verifierNumero(x.getNumero());
        if (x.getSolde() == null) {
            x.setSolde(BigDecimal.ZERO);
        }
        if (x.getSolde().signum() < 0) {
            throw new InvalidOperationException("le solde initial ne peut pas etre negatif");
        }
        Regles.format(x.getSolde());
        if (!repo.findByNumero(x.getNumero()).isEmpty()) {
            throw new EntityAlreadyExistsException("un compte avec ce numero existe deja");
        }
        x.setId(UUID.randomUUID());
        repo.persist(x);
        if (x.getSolde().signum() > 0) {
            tracer(null, x.getId(), TypeTransaction.CREDIT, x.getSolde(), "solde initial");
        }
        return x;
    }

    @Transactional(rollbackOn = Exception.class)
    public Compte update(Compte x) throws EntityNotFoundException, InvalidOperationException {
        Compte c = exiger(x.getId() == null ? null : repo.verrouiller(x.getId()));
        verifierNumero(x.getNumero());
        if (x.getSolde() == null || x.getSolde().signum() < 0) {
            throw new InvalidOperationException("le solde ne peut pas etre negatif");
        }
        Regles.format(x.getSolde());
        if (repo.findByNumero(x.getNumero()).stream().anyMatch(o -> !o.getId().equals(c.getId()))) {
            throw new InvalidOperationException("un autre compte utilise deja ce numero");
        }
        BigDecimal ecart = x.getSolde().subtract(c.getSolde());
        if (ecart.signum() != 0) {
            tracer(null, c.getId(), ecart.signum() > 0 ? TypeTransaction.CREDIT : TypeTransaction.DEBIT,
                    ecart.abs(), "ajustement du solde par modification du compte");
        }
        c.setNumero(x.getNumero());
        // absent de la demande : on garde le proprietaire actuel
        if (x.getProprietaireId() != null) {
            c.setProprietaireId(x.getProprietaireId());
        }
        c.setSolde(x.getSolde());
        return c;
    }

    /** L'historique (transactions, paiements) est conserve. */
    @Transactional(rollbackOn = Exception.class)
    public void remove(UUID id) {
        Compte c = repo.verrouiller(id);
        if (c != null) {
            repo.remove(c);
        }
    }

    @Transactional(rollbackOn = Exception.class)
    public Compte crediter(UUID id, BigDecimal montant, String cle)
            throws EntityNotFoundException, InvalidOperationException, ConflitException {
        Regles.montant(montant);
        Compte c = exiger(repo.verrouiller(id));
        String empreinte = empreinte("crediter", id, montant);
        if (idempotence.dejaExecutee(cle, empreinte) == null) {
            ajouter(c, montant);
            Transaction t = tracer(null, id, TypeTransaction.CREDIT, montant, "credit du compte");
            idempotence.memoriser(cle, empreinte, t.getId());
        }
        return c;
    }

    /** Un refus pour solde insuffisant est trace : d'ou dontRollbackOn. */
    @Transactional(rollbackOn = Exception.class, dontRollbackOn = SoldeInsuffisantException.class)
    public Compte debiter(UUID id, BigDecimal montant, String cle, UUID clientId)
            throws EntityNotFoundException, InvalidOperationException, ConflitException, AccesRefuseException {
        Regles.montant(montant);
        Compte c = exiger(repo.verrouiller(id));
        verifierProprietaire(c, clientId);
        String empreinte = empreinte("debiter", id, montant);
        if (idempotence.dejaExecutee(cle, empreinte) != null) {
            return c;
        }
        if (!soldeSuffisant(c, montant)) {
            transactions.persist(new Transaction(null, id, TypeTransaction.DEBIT, montant,
                    StatutTransaction.REFUSE, false, "solde insuffisant"));
            throw new SoldeInsuffisantException("solde insuffisant");
        }
        c.setSolde(c.getSolde().subtract(montant));
        Transaction t = tracer(null, id, TypeTransaction.DEBIT, montant, "debit du compte");
        idempotence.memoriser(cle, empreinte, t.getId());
        return c;
    }

    /** Un compte sans proprietaire ne peut donc pas payer pour un client. */
    public void verifierProprietaire(Compte c, UUID clientId) throws AccesRefuseException {
        if (!Objects.equals(c.getProprietaireId(), clientId)) {
            throw new AccesRefuseException("ce compte n'appartient pas au client");
        }
    }

    public boolean soldeSuffisant(Compte c, BigDecimal montant) {
        return c.getSolde().compareTo(montant) >= 0;
    }

    /** Le compte doit etre verrouille. */
    public void ajouter(Compte c, BigDecimal montant) throws InvalidOperationException {
        BigDecimal nouveau = c.getSolde().add(montant);
        if (nouveau.compareTo(Regles.MAXIMUM) > 0) {
            throw new InvalidOperationException("solde maximal depasse");
        }
        c.setSolde(nouveau);
    }

    private Transaction tracer(UUID paiementId, UUID compteId, TypeTransaction type, BigDecimal montant,
            String description) {
        Transaction t = new Transaction(paiementId, compteId, type, montant, StatutTransaction.REUSSI,
                true, description);
        transactions.persist(t);
        return t;
    }

    private static String empreinte(String operation, UUID id, BigDecimal montant) {
        return operation + "|" + id + "|" + montant.stripTrailingZeros().toPlainString();
    }

    private static void verifierNumero(String numero) throws InvalidOperationException {
        if (numero == null || numero.trim().isEmpty()) {
            throw new InvalidOperationException("le numero de compte est obligatoire");
        }
        Regles.texte(numero, "numero");
    }

    private static Compte exiger(Compte c) throws EntityNotFoundException {
        if (c == null) {
            throw new EntityNotFoundException("compte introuvable");
        }
        return c;
    }
}

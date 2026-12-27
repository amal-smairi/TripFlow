package enit.tour.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.tour.client.ServicesDistants;
import enit.tour.domain.CauseEchec;
import enit.tour.domain.Etape;
import enit.tour.domain.EtatEtape;
import enit.tour.domain.ReservationTour;
import enit.tour.domain.StatutTour;
import enit.tour.exceptions.*;
import enit.tour.repository.ReservationTourRepository;

/**
 * Orchestrateur de la saga : vol, puis hotel, puis paiement.
 * Si une etape echoue, les etapes deja faites sont annulees dans l'ordre inverse.
 */
@ApplicationScoped
public class OrchestrateurTour {

    @Inject
    ReservationTourRepository repo;
    @Inject
    ServicesDistants services;

    /** Reservations en cours de traitement : evite que deux threads compensent la meme. */
    private final Set<UUID> verrous = ConcurrentHashMap.newKeySet();

    public List<ReservationTour> findAll() {
        return repo.findAll();
    }

    public List<ReservationTour> findByClient(UUID clientId) {
        return repo.findByClient(clientId);
    }

    public ReservationTour findById(UUID id) throws EntityNotFoundException {
        ReservationTour r = repo.findById(id);
        if (r == null) {
            throw new EntityNotFoundException("reservation introuvable");
        }
        return r;
    }

    /** Reservation deja creee avec cette cle par ce client, ou null. */
    public ReservationTour dejaTraitee(String cle, UUID clientId, UUID volId, UUID chambreId, UUID compteId,
            BigDecimal montant) throws ConflitException {
        ReservationTour r = cle == null ? null : repo.findByCle(cle);
        if (r != null && !(clientId.equals(r.getClientId()) && r.getVolId().equals(volId) && r.getChambreId().equals(chambreId)
                && r.getCompteId().equals(compteId) && r.getMontant().compareTo(montant) == 0)) {
            throw new ConflitException("cette Idempotency-Key a deja servi pour une autre demande");
        }
        return r;
    }

    public ReservationTour reserver(String cle, UUID clientId, UUID volId, UUID chambreId, UUID compteId,
            BigDecimal montant) {
        ReservationTour r = new ReservationTour();
        r.setId(UUID.randomUUID());
        r.setCleIdempotence(cle);
        r.setClientId(clientId);
        r.setVolId(volId);
        r.setChambreId(chambreId);
        r.setCompteId(compteId);
        r.setMontant(montant);
        r.setCreeLe(Instant.now());

        verrous.add(r.getId());
        try {
            repo.insert(r);
            executer(r);
            return r;
        } finally {
            verrous.remove(r.getId());
        }
    }

    /** Annulation demandee par le client : meme compensation que pour un echec. */
    public ReservationTour annuler(UUID id) throws EntityNotFoundException, ConflitException {
        findById(id);
        if (!verrous.add(id)) {
            throw new ConflitException("reservation en cours de traitement");
        }
        try {
            ReservationTour r = findById(id);
            if (r.getStatut() == StatutTour.ANNULEE) {
                return r;
            }
            if (r.getStatut() != StatutTour.CONFIRMEE) {
                throw new ConflitException("annulation impossible : statut " + r.getStatut());
            }
            r.setMotif("annulation demandee par le client");
            compenser(r);
            return r;
        } finally {
            verrous.remove(id);
        }
    }

    /** Appelee au demarrage puis regulierement : mene chaque reservation vers un etat final. */
    public void reprendre() {
        for (ReservationTour trouvee : repo.findNonTerminees()) {
            UUID id = trouvee.getId();
            if (!verrous.add(id)) {
                continue;
            }
            try {
                ReservationTour r = repo.findById(id);
                if (r.getStatut() == StatutTour.EN_COURS) {
                    reprendreInterrompue(r);
                } else if (r.getStatut() == StatutTour.EN_COMPENSATION) {
                    marquerIncertaines(r);
                    compenser(r);
                }
            } finally {
                verrous.remove(id);
            }
        }
    }

    private void executer(ReservationTour r) {
        for (Etape etape : Etape.values()) {
            r.changerEtat(etape, EtatEtape.EN_COURS);
            repo.save(r);
            try {
                services.executer(etape, r);
                r.changerEtat(etape, EtatEtape.FAITE);
                if (etape == Etape.PAIEMENT) {
                    r.setPaiementConfirme(true);
                }
                repo.save(r);
            } catch (RefusMetierException e) {
                echouer(r, etape, EtatEtape.REFUSEE, CauseEchec.REFUS_METIER, e);
                return;
            } catch (ServiceIndisponibleException e) {
                echouer(r, etape, EtatEtape.NON_FAITE, CauseEchec.SERVICE_INDISPONIBLE, e);
                return;
            } catch (ResultatIncertainException e) {
                echouer(r, etape, EtatEtape.INCERTAINE, CauseEchec.RESULTAT_INCERTAIN, e);
                return;
            }
        }
        r.setStatut(StatutTour.CONFIRMEE);
        repo.save(r);
    }

    private void echouer(ReservationTour r, Etape etape, EtatEtape etat, CauseEchec cause, Exception e) {
        r.changerEtat(etape, etat);
        r.setCauseEchec(cause);
        r.setMotif(e.getMessage());
        compenser(r);
    }

    private void compenser(ReservationTour r) {
        r.setStatut(StatutTour.EN_COMPENSATION);
        repo.save(r);

        Etape[] etapes = Etape.values();
        for (int i = etapes.length - 1; i >= 0; i--) {
            Etape etape = etapes[i];
            EtatEtape avant = r.etat(etape);
            // le paiement est aussi annule si son resultat est inconnu : paiement-service sait trancher
            boolean paiement = etape == Etape.PAIEMENT;
            if (avant != EtatEtape.FAITE
                    && !(paiement && (avant == EtatEtape.INCERTAINE || avant == EtatEtape.A_ANNULER))) {
                continue;
            }
            r.changerEtat(etape, EtatEtape.ANNULATION_EN_COURS);
            repo.save(r);
            try {
                services.compenser(etape, r);
                r.changerEtat(etape, EtatEtape.ANNULEE);
            } catch (ServiceIndisponibleException e) {
                // rien n'a ete fait : reprendre() reessaiera
                r.changerEtat(etape, paiement ? EtatEtape.A_ANNULER : EtatEtape.FAITE);
            } catch (ResultatIncertainException e) {
                r.changerEtat(etape, paiement ? EtatEtape.A_ANNULER : EtatEtape.INCERTAINE);
            } catch (RefusMetierException e) {
                r.changerEtat(etape, EtatEtape.INCERTAINE);
                r.setMotif(e.getMessage());
            }
            repo.save(r);
        }

        if (!r.contient(EtatEtape.FAITE) && !r.contient(EtatEtape.A_ANNULER)) {
            r.setStatut(r.contient(EtatEtape.INCERTAINE) ? StatutTour.A_VERIFIER : StatutTour.ANNULEE);
            repo.save(r);
        }
    }

    /** Le service s'est arrete au milieu d'une reservation. */
    private void reprendreInterrompue(ReservationTour r) {
        boolean toutFait = true;
        for (Etape etape : Etape.values()) {
            toutFait &= r.etat(etape) == EtatEtape.FAITE;
        }
        if (toutFait) {
            r.setStatut(StatutTour.CONFIRMEE);
            repo.save(r);
            return;
        }
        marquerIncertaines(r);
        r.setCauseEchec(CauseEchec.RESULTAT_INCERTAIN);
        r.setMotif("tour-service arrete pendant la reservation");
        compenser(r);
    }

    private void marquerIncertaines(ReservationTour r) {
        for (Etape etape : Etape.values()) {
            EtatEtape etat = r.etat(etape);
            if (etape == Etape.PAIEMENT && etat == EtatEtape.ANNULATION_EN_COURS) {
                r.changerEtat(etape, EtatEtape.A_ANNULER);
            } else if (etat == EtatEtape.EN_COURS || etat == EtatEtape.ANNULATION_EN_COURS) {
                r.changerEtat(etape, EtatEtape.INCERTAINE);
            }
        }
    }
}

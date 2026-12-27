package enit.tour.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import enit.tour.client.ServicesDistants;
import enit.tour.domain.Etape;
import enit.tour.domain.EtatEtape;
import enit.tour.domain.ReservationTour;
import enit.tour.domain.StatutTour;
import enit.tour.exceptions.*;
import enit.tour.repository.ReservationTourRepository;

/** Tests de la saga seule : services distants et base simules, pas besoin de demarrer Quarkus. */
public class OrchestrateurTourTest {

    /** Note chaque appel ("+VOL" = action, "-VOL" = compensation) et echoue sur demande. */
    static class ServicesSimules extends ServicesDistants {
        final List<String> appels = new ArrayList<>();
        final Map<String, Exception> pannes = new HashMap<>();

        @Override
        public void executer(Etape e, ReservationTour r)
                throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
            appeler("+" + e);
        }

        @Override
        public void compenser(Etape e, ReservationTour r)
                throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
            appeler("-" + e);
        }

        private void appeler(String appel)
                throws RefusMetierException, ServiceIndisponibleException, ResultatIncertainException {
            appels.add(appel);
            Exception panne = pannes.get(appel);
            if (panne instanceof RefusMetierException) {
                throw (RefusMetierException) panne;
            } else if (panne instanceof ServiceIndisponibleException) {
                throw (ServiceIndisponibleException) panne;
            } else if (panne instanceof ResultatIncertainException) {
                throw (ResultatIncertainException) panne;
            }
        }
    }

    static class BaseSimulee extends ReservationTourRepository {
        final Map<UUID, ReservationTour> table = new HashMap<>();

        @Override
        public ReservationTour findById(UUID id) {
            return table.get(id);
        }

        @Override
        public List<ReservationTour> findNonTerminees() {
            return table.values().stream().filter(r -> r.getStatut() == StatutTour.EN_COURS
                    || r.getStatut() == StatutTour.EN_COMPENSATION).collect(Collectors.toList());
        }

        @Override
        public void insert(ReservationTour r) {
            table.put(r.getId(), r);
        }

        @Override
        public void save(ReservationTour r) {
            table.put(r.getId(), r);
        }
    }

    final ServicesSimules services = new ServicesSimules();
    final BaseSimulee base = new BaseSimulee();
    final OrchestrateurTour orchestrateur = new OrchestrateurTour();

    public OrchestrateurTourTest() {
        orchestrateur.services = services;
        orchestrateur.repo = base;
    }

    private ReservationTour reserver() {
        return orchestrateur.reserver(null, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100"));
    }

    @Test
    public void toutReussit() {
        assertEquals(StatutTour.CONFIRMEE, reserver().getStatut());
        assertEquals(List.of("+VOL", "+HOTEL", "+PAIEMENT"), services.appels);
    }

    @Test
    public void paiementRefuseAnnuleHotelPuisVol() {
        services.pannes.put("+PAIEMENT", new RefusMetierException("solde insuffisant"));
        ReservationTour r = reserver();
        assertEquals(StatutTour.ANNULEE, r.getStatut());
        assertEquals(EtatEtape.REFUSEE, r.getEtatPaiement());
        assertEquals(List.of("+VOL", "+HOTEL", "+PAIEMENT", "-HOTEL", "-VOL"), services.appels);
    }

    @Test
    public void volRefuseNAnnuleRien() {
        services.pannes.put("+VOL", new RefusMetierException("plus de siege"));
        assertEquals(StatutTour.ANNULEE, reserver().getStatut());
        assertEquals(List.of("+VOL"), services.appels);
    }

    @Test
    public void compensationReprisePlusTardJusquaConvergence() {
        services.pannes.put("+PAIEMENT", new RefusMetierException("solde insuffisant"));
        services.pannes.put("-HOTEL", new ServiceIndisponibleException("hotel arrete"));
        ReservationTour r = reserver();
        assertEquals(StatutTour.EN_COMPENSATION, r.getStatut());
        assertEquals(EtatEtape.ANNULEE, r.getEtatVol());

        services.pannes.clear();
        services.appels.clear();
        orchestrateur.reprendre();
        assertEquals(StatutTour.ANNULEE, r.getStatut());
        // le vol, deja libere, ne l'est pas une deuxieme fois
        assertEquals(List.of("-HOTEL"), services.appels);
    }

    @Test
    public void paiementSansReponseDemandeUneVerification() {
        services.pannes.put("+PAIEMENT", new ResultatIncertainException("timeout"));
        ReservationTour r = reserver();
        assertEquals(StatutTour.ANNULEE, r.getStatut());
        assertEquals(EtatEtape.ANNULEE, r.getEtatPaiement());
        assertEquals(List.of("+VOL", "+HOTEL", "+PAIEMENT", "-PAIEMENT", "-HOTEL", "-VOL"), services.appels);
    }

    @Test
    public void annulationDuPaiementRejoueeJusquaConvergence() {
        services.pannes.put("+PAIEMENT", new ResultatIncertainException("timeout"));
        services.pannes.put("-PAIEMENT", new ServiceIndisponibleException("paiement arrete"));
        ReservationTour r = reserver();
        assertEquals(StatutTour.EN_COMPENSATION, r.getStatut());
        assertEquals(EtatEtape.A_ANNULER, r.getEtatPaiement());

        services.pannes.clear();
        orchestrateur.reprendre();
        assertEquals(StatutTour.ANNULEE, r.getStatut());
    }

    @Test
    public void crashPendantHotelEstRepris() {
        ReservationTour r = new ReservationTour();
        r.setId(UUID.randomUUID());
        r.setEtatVol(EtatEtape.FAITE);
        r.setEtatHotel(EtatEtape.EN_COURS);
        base.insert(r);

        orchestrateur.reprendre();
        assertEquals(StatutTour.A_VERIFIER, r.getStatut());
        assertEquals(EtatEtape.INCERTAINE, r.getEtatHotel());
        assertEquals(List.of("-VOL"), services.appels);
    }

    @Test
    public void annulationClientRembourseEtLibereUneSeuleFois() throws Exception {
        ReservationTour r = reserver();
        services.appels.clear();
        orchestrateur.annuler(r.getId());
        orchestrateur.annuler(r.getId());
        assertEquals(StatutTour.ANNULEE, r.getStatut());
        assertEquals(List.of("-PAIEMENT", "-HOTEL", "-VOL"), services.appels);
    }

    @Test
    public void annulationRefuseeSiAVerifier() {
        services.pannes.put("+HOTEL", new ResultatIncertainException("timeout"));
        ReservationTour r = reserver();
        assertThrows(ConflitException.class, () -> orchestrateur.annuler(r.getId()));
    }
}
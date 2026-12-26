package enit.reservation.service;

import enit.reservation.domain.Reservation;
import enit.reservation.repository.ReservationRepository;
import enit.reservation.saga.PartenairesHttp;
import enit.reservation.saga.Saga;
import io.quarkus.scheduler.Scheduled;
import java.time.Duration;
import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Seul composant qui fait avancer les sagas (pas d'execution concurrente). */
@ApplicationScoped
public class SagaScheduler {

    @Inject
    ReservationRepository repo;

    @ConfigProperty(name = "partenaires.paiement.url")
    String paiement;
    @ConfigProperty(name = "partenaires.hotel.url")
    String hotel;
    @ConfigProperty(name = "partenaires.vol.url")
    String vol;
    @ConfigProperty(name = "partenaires.timeout-secondes")
    int timeout;

    private Saga saga;

    @PostConstruct
    void init() {
        saga = new Saga(new PartenairesHttp(paiement, hotel, vol, Duration.ofSeconds(timeout)), repo::update);
    }

    @Scheduled(every = "{saga.periode}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void traiter() {
        for (Reservation r : repo.findEnCours()) {
            saga.avancer(r);
        }
    }
}

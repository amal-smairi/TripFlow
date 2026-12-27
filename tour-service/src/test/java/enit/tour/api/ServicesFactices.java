package enit.tour.api;

import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;

import enit.tour.client.ServicesDistants;
import enit.tour.domain.Etape;
import enit.tour.domain.ReservationTour;
import io.quarkus.test.Mock;

/** Vol, hotel et paiement acceptent tout : ces tests portent sur l'API de tour-service. */
@Mock
@ApplicationScoped
public class ServicesFactices extends ServicesDistants {

    @Override
    public void executer(Etape etape, ReservationTour r) {
        if (etape == Etape.PAIEMENT) {
            r.setPaiementId(UUID.randomUUID());
        }
    }

    @Override
    public void compenser(Etape etape, ReservationTour r) {
        // rien a annuler
    }
}

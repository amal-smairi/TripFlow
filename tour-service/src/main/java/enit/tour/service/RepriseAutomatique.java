package enit.tour.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.event.Observes;
import javax.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;

/** Relance periodiquement les reservations non terminees (convergence). */
@ApplicationScoped
public class RepriseAutomatique {

    private static final Logger LOG = Logger.getLogger(RepriseAutomatique.class);

    @Inject
    OrchestrateurTour orchestrateur;
    @ConfigProperty(name = "reprise.intervalle-s")
    long intervalle;

    private ScheduledExecutorService planificateur;

    void demarrer(@Observes StartupEvent e) {
        planificateur = Executors.newSingleThreadScheduledExecutor();
        planificateur.scheduleWithFixedDelay(this::reprendre, 0, intervalle, TimeUnit.SECONDS);
    }

    void arreter(@Observes ShutdownEvent e) {
        planificateur.shutdown();
    }

    private void reprendre() {
        try {
            orchestrateur.reprendre();
        } catch (RuntimeException ex) {
            // sans ce catch, le planificateur s'arreterait definitivement
            LOG.error("reprise impossible, nouvel essai au prochain passage", ex);
        }
    }
}

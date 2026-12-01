package enit.hotel.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.Transactional;

import enit.hotel.domain.Chambre;
import enit.hotel.exceptions.*;

@ApplicationScoped
public class ChambreRepository {

    @Inject
    EntityManager em;

    public List<Chambre> findAll() {
        return em.createQuery("from Chambre", Chambre.class).getResultList();
    }

    public Chambre findById(UUID id) throws EntityNotFoundException {
        Chambre x = em.find(Chambre.class, id);
        if (x != null) {
            return x;
        }
        throw new EntityNotFoundException("chambre introuvable");
    }

    @Transactional
    public Chambre insert(Chambre x) throws EntityAlreadyExistsException {
        if (x.getId() != null) {
            throw new EntityAlreadyExistsException("l'id est genere par le serveur : ne pas l'envoyer");
        }
        x.setId(UUID.randomUUID());
        em.persist(x);
        return x;
    }

    @Transactional
    public Chambre update(Chambre x) throws EntityNotFoundException {
        if (x.getId() == null || em.find(Chambre.class, x.getId()) == null) {
            throw new EntityNotFoundException("chambre introuvable");
        }
        return em.merge(x);
    }

    @Transactional
    public void delete(UUID id) {
        Chambre x = em.find(Chambre.class, id);
        if (x != null) {
            em.remove(x);
        }
    }

}

package enit.vol.repository;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.transaction.Transactional;

import enit.vol.domain.Vol;
import enit.vol.exceptions.*;

@ApplicationScoped
public class VolRepository {

    @Inject
    EntityManager em;

    public List<Vol> findAll() {
        return em.createQuery("from Vol", Vol.class).getResultList();
    }

    public Vol findById(UUID id) throws EntityNotFoundException {
        Vol x = em.find(Vol.class, id);
        if (x != null) {
            return x;
        }
        throw new EntityNotFoundException("vol introuvable");
    }

    @Transactional
    public Vol insert(Vol x) throws EntityAlreadyExistsException {
        if (x.getId() != null) {
            throw new EntityAlreadyExistsException("l'id est genere par le serveur : ne pas l'envoyer");
        }
        if (numeroExists(x.getNumero())) {
            throw new EntityAlreadyExistsException("numero de vol deja utilise");
        }
        x.setId(UUID.randomUUID());
        em.persist(x);
        return x;
    }

    @Transactional
    public Vol update(Vol x) throws EntityNotFoundException, EntityAlreadyExistsException {
        if (x.getId() == null || em.find(Vol.class, x.getId()) == null) {
            throw new EntityNotFoundException("vol introuvable");
        }
        if (numeroExistsForAnotherVol(x.getNumero(), x.getId())) {
            throw new EntityAlreadyExistsException("numero de vol deja utilise");
        }
        return em.merge(x);
    }

    @Transactional
    public void delete(UUID id) {
        Vol x = em.find(Vol.class, id);
        if (x != null) {
            em.remove(x);
        }
    }

    private boolean numeroExists(String numero) {
        Long count = em.createQuery("select count(v) from Vol v where v.numero = :numero", Long.class)
                .setParameter("numero", numero)
                .getSingleResult();
        return count > 0;
    }

    private boolean numeroExistsForAnotherVol(String numero, UUID id) {
        Long count = em.createQuery("select count(v) from Vol v where v.numero = :numero and v.id <> :id", Long.class)
                .setParameter("numero", numero)
                .setParameter("id", id)
                .getSingleResult();
        return count > 0;
    }
}

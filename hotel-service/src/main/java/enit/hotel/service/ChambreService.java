package enit.hotel.service;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.hotel.domain.Chambre;
import enit.hotel.exceptions.*;
import enit.hotel.repository.ChambreRepository;

@ApplicationScoped
public class ChambreService {

    @Inject
    ChambreRepository repo;

    public List<Chambre> findAll() {
        return repo.findAll();
    }

    public Chambre findById(UUID id) throws EntityNotFoundException {
        return repo.findById(id);
    }

    public Chambre create(Chambre x) throws EntityAlreadyExistsException {
        return repo.insert(x);
    }

    public Chambre update(Chambre x) throws EntityNotFoundException {
        return repo.update(x);
    }

    public void remove(UUID id) {
        repo.delete(id);
    }

    public Chambre reserver(UUID id) throws EntityNotFoundException, InvalidOperationException {
        Chambre c = repo.findById(id);
        if (c.getNombreDispo() <= 0) {
            throw new InvalidOperationException("plus de chambre disponible");
        }
        c.setNombreDispo(c.getNombreDispo() - 1);
        return repo.update(c);
    }

    public Chambre liberer(UUID id) throws EntityNotFoundException {
        Chambre c = repo.findById(id);
        c.setNombreDispo(c.getNombreDispo() + 1);
        return repo.update(c);
    }

}

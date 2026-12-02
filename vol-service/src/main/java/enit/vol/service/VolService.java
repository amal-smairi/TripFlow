package enit.vol.service;

import java.util.List;
import java.util.UUID;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

import enit.vol.domain.Vol;
import enit.vol.exceptions.*;
import enit.vol.repository.VolRepository;

@ApplicationScoped
public class VolService {

    @Inject
    VolRepository repo;

    public List<Vol> findAll() {
        return repo.findAll();
    }

    public Vol findById(UUID id) throws EntityNotFoundException {
        return repo.findById(id);
    }

    public Vol create(Vol x) throws EntityAlreadyExistsException, InvalidOperationException {
        validate(x);
        return repo.insert(x);
    }

    public Vol update(Vol x)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        validate(x);
        return repo.update(x);
    }

    public void remove(UUID id) {
        repo.delete(id);
    }

    public Vol reserver(UUID id)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        Vol vol = repo.findById(id);
        if (vol.getNombreDispo() <= 0) {
            throw new InvalidOperationException("plus de siege disponible");
        }
        vol.setNombreDispo(vol.getNombreDispo() - 1);
        return repo.update(vol);
    }

    public Vol liberer(UUID id)
            throws EntityNotFoundException, EntityAlreadyExistsException, InvalidOperationException {
        Vol vol = repo.findById(id);
        if (vol.getNombreDispo() == Integer.MAX_VALUE) {
            throw new InvalidOperationException("nombre de sieges disponible trop eleve");
        }
        vol.setNombreDispo(vol.getNombreDispo() + 1);
        return repo.update(vol);
    }

    private void validate(Vol vol) throws InvalidOperationException {
        if (vol == null || vol.getNumero() == null || vol.getNumero().isBlank()) {
            throw new InvalidOperationException("le numero de vol est obligatoire");
        }
        if (vol.getNombreDispo() < 0) {
            throw new InvalidOperationException("le nombre de sieges disponible ne peut pas etre negatif");
        }
    }
}

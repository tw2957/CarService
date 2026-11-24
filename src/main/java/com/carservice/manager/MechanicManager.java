package com.carservice.manager;

import com.carservice.domain.Mechanic;
import com.carservice.repository.MechanicRepository;
import com.carservice.service.MechanicNotFoundException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MechanicManager {
    private final MechanicRepository repository;

    public MechanicManager(MechanicRepository repository) {
        this.repository = repository;
    }

    public Mechanic save(Mechanic mechanic) {
        return repository.save(mechanic);
    }

    public Mechanic getById(long id) {
        return repository.findById(id).orElseThrow(() -> new MechanicNotFoundException(id));
    }

    public boolean existsById(Long id) {
        return repository.findById(id).isPresent();
    }

    public List<Mechanic> findAll() {
        return repository.findAll();
    }
}

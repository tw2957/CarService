package com.carservice.manager;

import com.carservice.domain.Mechanic;
import com.carservice.repository.MechanicRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class MechanicManager {
    private final MechanicRepository repository;

    public MechanicManager(MechanicRepository repository) {
        this.repository = repository;
    }

    public Mechanic save(Mechanic mechanic) {
        return repository.save(mechanic);
    }

    public Optional<Mechanic> findById(Long id) {
        return repository.findById(id);
    }

    public boolean existsById(Long id) {
        return repository.existsById(id);
    }

    public List<Mechanic> findAll() {
        return repository.findAll();
    }
}

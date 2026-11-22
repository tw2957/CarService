package com.carservice.repository.memory;

import com.carservice.domain.Mechanic;
import com.carservice.repository.MechanicRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryMechanicRepository implements MechanicRepository {
    private final Map<Long, Mechanic> mechanics = new HashMap<>();

    @Override
    public Mechanic save(Mechanic mechanic) {
        if (mechanic == null) {
            throw new IllegalArgumentException("Mechanic must not be null");
        }
        mechanics.put(mechanic.getId(), mechanic);
        return mechanic;
    }

    @Override
    public Optional<Mechanic> findById(Long id) {
        return Optional.ofNullable(mechanics.get(id));
    }

    @Override
    public List<Mechanic> findAll() {
        return new ArrayList<>(mechanics.values());
    }
}

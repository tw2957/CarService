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
    private long sequence = 1;

    @Override
    public Mechanic save(Mechanic mechanic) {
        if (mechanic == null) {
            throw new IllegalArgumentException("Mechanic must not be null");
        }
        if (mechanic.getId() == null) {
            setId(mechanic, sequence++);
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

    private static void setId(Mechanic mechanic, long id) {
        try {
            java.lang.reflect.Field field = Mechanic.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(mechanic, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign mechanic id", exception);
        }
    }
}

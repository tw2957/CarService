package com.carservice.repository;

import com.carservice.domain.Mechanic;

import java.util.List;
import java.util.Optional;

public interface MechanicRepository {
    Mechanic save(Mechanic mechanic);
    Optional<Mechanic> findById(Long id);
    List<Mechanic> findAll();
}

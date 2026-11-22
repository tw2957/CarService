package com.carservice.repository;

import com.carservice.domain.Mechanic;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaMechanicRepository extends MechanicRepository, JpaRepository<Mechanic, Long> {
}

package com.carservice.repository;

import com.carservice.domain.Mechanic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JpaMechanicRepository extends MechanicRepository, JpaRepository<Mechanic, Long> {
    @Override
    @Query("select mechanic from Mechanic mechanic where mechanic.id = :id")
    Optional<Mechanic> findById(@Param("id") Long id);

    @Override
    @Query("select mechanic from Mechanic mechanic")
    List<Mechanic> findAll();
}

package com.carservice.repository;

import com.carservice.domain.Car;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaCarRepository extends CarRepository, JpaRepository<Car, Long> {
    @Override
    Optional<Car> findByVin(String vin);
}

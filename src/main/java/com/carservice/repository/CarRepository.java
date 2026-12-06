package com.carservice.repository;

import com.carservice.domain.Car;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long> {
    @EntityGraph(attributePaths = "owner")
    @Override
    Optional<Car> findById(Long id);

    @EntityGraph(attributePaths = "owner")
    @Query("SELECT c FROM Car c WHERE c.vin = :vin")
    Optional<Car> findByVin(@Param("vin") String vin);

    @EntityGraph(attributePaths = "owner")
    @Override
    List<Car> findAll();

    @Query("SELECT COUNT(c) > 0 FROM Car c WHERE c.vin = :vin")
    boolean existsByVin(@Param("vin") String vin);
}

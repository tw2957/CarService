package com.carservice.repository;

import com.carservice.domain.Car;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long> {
    @Query("SELECT c FROM Car c WHERE c.vin = :vin")
    Optional<Car> findByVin(@Param("vin") String vin);

    @Query("SELECT COUNT(c) > 0 FROM Car c WHERE c.vin = :vin")
    boolean existsByVin(@Param("vin") String vin);
}

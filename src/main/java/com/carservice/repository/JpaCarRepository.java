package com.carservice.repository;

import com.carservice.domain.Car;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JpaCarRepository extends CarRepository, JpaRepository<Car, Long> {
    @Override
    @Query("select car from Car car where car.id = :id")
    Optional<Car> findById(@Param("id") Long id);

    @Override
    @Query("select car from Car car where car.vin = :vin")
    Optional<Car> findByVin(@Param("vin") String vin);

    @Override
    @Query("select car from Car car")
    List<Car> findAll();
}

package com.carservice.repository;

import com.carservice.domain.Car;

import java.util.List;
import java.util.Optional;

public interface CarRepository {
    Car save(Car car);
    Optional<Car> findByVin(String vin);
    List<Car> findAll();
}

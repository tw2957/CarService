package com.carservice.manager;

import com.carservice.domain.Car;
import com.carservice.repository.CarRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class CarManager {
    private final CarRepository repository;

    public CarManager(CarRepository repository) {
        this.repository = repository;
    }

    public Car save(Car car) {
        return repository.save(car);
    }

    public boolean existsByVin(String vin) {
        return repository.findByVin(vin).isPresent();
    }

    public Optional<Car> findByVin(String vin) {
        return repository.findByVin(vin);
    }

    public List<Car> findAll() {
        return repository.findAll();
    }
}

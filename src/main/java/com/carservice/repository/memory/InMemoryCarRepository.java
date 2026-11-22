package com.carservice.repository.memory;

import com.carservice.domain.Car;
import com.carservice.repository.CarRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryCarRepository implements CarRepository {
    private final Map<String, Car> cars = new HashMap<>();

    @Override
    public Car save(Car car) {
        if (car == null) {
            throw new IllegalArgumentException("Car must not be null");
        }
        cars.put(car.getVin(), car);
        return car;
    }

    @Override
    public Optional<Car> findByVin(String vin) {
        return Optional.ofNullable(cars.get(vin));
    }

    @Override
    public List<Car> findAll() {
        return new ArrayList<>(cars.values());
    }
}

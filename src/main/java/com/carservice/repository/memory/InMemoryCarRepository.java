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
    private long sequence = 1;

    @Override
    public Car save(Car car) {
        if (car == null) {
            throw new IllegalArgumentException("Car must not be null");
        }
        if (car.getId() == null) {
            setId(car, sequence++);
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

    private static void setId(Car car, long id) {
        try {
            java.lang.reflect.Field field = Car.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(car, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign car id", exception);
        }
    }
}

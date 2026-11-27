package com.carservice.manager;

import com.carservice.domain.Car;
import com.carservice.repository.CarRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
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

    public Optional<Car> findById(Long id) {
        return repository.findById(id);
    }

    public boolean existsById(Long id) {
        return repository.existsById(id);
    }

    public boolean existsByVin(String vin) {
        String normalizedVin = normalizeVin(vin);
        return !normalizedVin.isEmpty() && repository.existsByVin(normalizedVin);
    }

    public Optional<Car> findByVin(String vin) {
        String normalizedVin = normalizeVin(vin);
        return normalizedVin.isEmpty()
                ? Optional.empty()
                : repository.findByVin(normalizedVin);
    }

    public List<Car> findAll() {
        return repository.findAll();
    }

    static String normalizeVin(String vin) {
        return vin == null ? "" : vin.trim().toUpperCase(Locale.ROOT);
    }
}

package com.carservice.manager;

import com.carservice.domain.Car;
import com.carservice.exception.DuplicateVinException;
import com.carservice.repository.CarRepository;
import org.springframework.dao.DataIntegrityViolationException;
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
        try {
            return repository.save(car);
        } catch (DataIntegrityViolationException exception) {
            if (isVinUniqueConstraintViolation(exception)) {
                throw new DuplicateVinException(car.getVin(), exception);
            }
            throw exception;
        }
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

    private static boolean isVinUniqueConstraintViolation(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {
                String constraintName = violation.getConstraintName();
                if ("cars_vin_key".equals(constraintName)
                        || "uk_cars_vin".equals(constraintName)) {
                    return true;
                }
            }
            cause = cause.getCause();
        }

        String message = exception.getMessage();
        return message != null
                && (message.contains("cars_vin_key") || message.contains("uk_cars_vin"));
    }
}

package com.carservice.service;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;
import java.util.stream.Collectors;

@Transactional(readOnly = true)
public class CarService {
    private final ClientManager clientManager;
    private final CarManager carManager;
    private final MechanicManager mechanicManager;

    public CarService(
            ClientManager clientManager,
            CarManager carManager,
            MechanicManager mechanicManager
    ) {
        this.clientManager = requireNonNull(clientManager, "Client manager");
        this.carManager = requireNonNull(carManager, "Car manager");
        this.mechanicManager = requireNonNull(mechanicManager, "Mechanic manager");
    }

    @Transactional
    public Client registerClient(Client client) {
        Client registeredClient = requireNonNull(client, "Client");
        if (registeredClient.getId() != null
                && clientManager.existsById(registeredClient.getId())) {
            throw new IllegalArgumentException(
                    "A client with id " + registeredClient.getId() + " is already registered");
        }
        return clientManager.save(registeredClient);
    }

    @Transactional
    public Car registerCar(Car car) {
        Car registeredCar = requireNonNull(car, "Car");
        String vin = registeredCar.getVin();
        if (carManager.existsByVin(vin)) {
            throw new IllegalArgumentException("A car with VIN '" + vin + "' is already registered");
        }
        if (registeredCar.getOwner().getId() == null
                || !clientManager.existsById(registeredCar.getOwner().getId())) {
            throw new IllegalArgumentException(
                    "Car owner with id " + registeredCar.getOwner().getId() + " must be registered first");
        }
        return carManager.save(registeredCar);
    }

    @Transactional
    public Mechanic registerMechanic(Mechanic mechanic) {
        Mechanic registeredMechanic = requireNonNull(mechanic, "Mechanic");
        if (registeredMechanic.getId() != null
                && mechanicManager.existsById(registeredMechanic.getId())) {
            throw new IllegalArgumentException(
                    "A mechanic with id " + registeredMechanic.getId() + " is already registered");
        }
        return mechanicManager.save(registeredMechanic);
    }

    public Optional<Car> findCarByVin(String vin) {
        if (vin == null || vin.isBlank()) {
            return Optional.empty();
        }
        return carManager.findByVin(vin.trim().toUpperCase(Locale.ROOT));
    }

    public List<Client> getClients() {
        return Collections.unmodifiableList(clientManager.findAll());
    }

    public Map<String, Car> getCars() {
        Map<String, Car> cars = carManager.findAll().stream()
                .collect(Collectors.toMap(Car::getVin, car -> car));
        return Collections.unmodifiableMap(cars);
    }

    public List<Mechanic> getMechanics() {
        return Collections.unmodifiableList(mechanicManager.findAll());
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        return value;
    }

}

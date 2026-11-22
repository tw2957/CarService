package com.carservice.service;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;

public final class CarService {
    private final List<Client> clients = new ArrayList<>();
    private final Map<String, Car> cars = new HashMap<>();
    private final List<Mechanic> mechanics = new ArrayList<>();

    public void registerClient(Client client) {
        Client registeredClient = requireNonNull(client, "Client");
        if (clients.stream().anyMatch(existingClient -> existingClient.getId() == registeredClient.getId())) {
            throw new IllegalArgumentException(
                    "A client with id " + registeredClient.getId() + " is already registered");
        }
        clients.add(registeredClient);
    }

    public void registerCar(Car car) {
        Car registeredCar = requireNonNull(car, "Car");
        String vin = registeredCar.getVin();
        if (cars.containsKey(vin)) {
            throw new IllegalArgumentException("A car with VIN '" + vin + "' is already registered");
        }
        if (!clients.contains(registeredCar.getOwner())) {
            throw new IllegalArgumentException(
                    "Car owner with id " + registeredCar.getOwner().getId() + " must be registered first");
        }
        cars.put(vin, registeredCar);
    }

    public void registerMechanic(Mechanic mechanic) {
        Mechanic registeredMechanic = requireNonNull(mechanic, "Mechanic");
        if (mechanics.stream().anyMatch(
                existingMechanic -> existingMechanic.getId() == registeredMechanic.getId())) {
            throw new IllegalArgumentException(
                    "A mechanic with id " + registeredMechanic.getId() + " is already registered");
        }
        mechanics.add(registeredMechanic);
    }

    public Optional<Car> findCarByVin(String vin) {
        if (vin == null || vin.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(cars.get(vin.trim().toUpperCase(Locale.ROOT)));
    }

    public List<Client> getClients() {
        return Collections.unmodifiableList(clients);
    }

    public Map<String, Car> getCars() {
        return Collections.unmodifiableMap(cars);
    }

    public List<Mechanic> getMechanics() {
        return Collections.unmodifiableList(mechanics);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        return value;
    }

}

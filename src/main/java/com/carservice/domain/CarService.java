package com.carservice.domain;

import com.carservice.domain.enums.OrderPriority;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.Locale;

public final class CarService {
    private final List<Client> clients = new ArrayList<>();
    private final Map<String, Car> cars = new LinkedHashMap<>();
    private final List<Mechanic> mechanics = new ArrayList<>();
    private final List<RepairOrder> orders = new ArrayList<>();
    private final AtomicLong nextOrderId = new AtomicLong(1);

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

    public RepairOrder createOrder(String vin, OrderPriority priority) {
        String normalizedVin = normalizeVin(vin);
        Car car = cars.get(normalizedVin);
        if (car == null) {
            throw new IllegalArgumentException("No registered car found for VIN '" + normalizedVin + "'");
        }
        if (priority == null) {
            throw new IllegalArgumentException("Order priority must not be null");
        }

        RepairOrder order = new RepairOrder(nextOrderId.getAndIncrement(), car, priority);
        orders.add(order);
        return order;
    }

    public Optional<RepairOrder> findOrderById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return orders.stream()
                .filter(order -> order.getId().equals(id))
                .findFirst();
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

    public List<RepairOrder> getOrders() {
        return Collections.unmodifiableList(orders);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        return Objects.requireNonNull(value, fieldName + " must not be null");
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    private static String normalizeVin(String value) {
        return requireNonBlank(value, "VIN").toUpperCase(Locale.ROOT);
    }
}

package com.carservice.service;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.repository.ClientRepository;
import com.carservice.repository.CarRepository;
import com.carservice.repository.MechanicRepository;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;
import java.util.stream.Collectors;

public class CarService {
    private final ClientRepository clientRepository;
    private final CarRepository carRepository;
    private final MechanicRepository mechanicRepository;

    public CarService(
            ClientRepository clientRepository,
            CarRepository carRepository,
            MechanicRepository mechanicRepository
    ) {
        this.clientRepository = requireNonNull(clientRepository, "Client repository");
        this.carRepository = requireNonNull(carRepository, "Car repository");
        this.mechanicRepository = requireNonNull(mechanicRepository, "Mechanic repository");
    }

    public CarService() {
        this(
                new com.carservice.repository.memory.InMemoryClientRepository(),
                new com.carservice.repository.memory.InMemoryCarRepository(),
                new com.carservice.repository.memory.InMemoryMechanicRepository()
        );
    }

    public void registerClient(Client client) {
        Client registeredClient = requireNonNull(client, "Client");
        if (clientRepository.findById(registeredClient.getId()).isPresent()) {
            throw new IllegalArgumentException(
                    "A client with id " + registeredClient.getId() + " is already registered");
        }
        clientRepository.save(registeredClient);
    }

    public void registerCar(Car car) {
        Car registeredCar = requireNonNull(car, "Car");
        String vin = registeredCar.getVin();
        if (carRepository.findByVin(vin).isPresent()) {
            throw new IllegalArgumentException("A car with VIN '" + vin + "' is already registered");
        }
        if (clientRepository.findById(registeredCar.getOwner().getId()).isEmpty()) {
            throw new IllegalArgumentException(
                    "Car owner with id " + registeredCar.getOwner().getId() + " must be registered first");
        }
        carRepository.save(registeredCar);
    }

    public void registerMechanic(Mechanic mechanic) {
        Mechanic registeredMechanic = requireNonNull(mechanic, "Mechanic");
        if (mechanicRepository.findById(registeredMechanic.getId()).isPresent()) {
            throw new IllegalArgumentException(
                    "A mechanic with id " + registeredMechanic.getId() + " is already registered");
        }
        mechanicRepository.save(registeredMechanic);
    }

    public Optional<Car> findCarByVin(String vin) {
        if (vin == null || vin.isBlank()) {
            return Optional.empty();
        }
        return carRepository.findByVin(vin.trim().toUpperCase(Locale.ROOT));
    }

    public List<Client> getClients() {
        return Collections.unmodifiableList(clientRepository.findAll());
    }

    public Map<String, Car> getCars() {
        Map<String, Car> cars = carRepository.findAll().stream()
                .collect(Collectors.toMap(Car::getVin, car -> car));
        return Collections.unmodifiableMap(cars);
    }

    public List<Mechanic> getMechanics() {
        return Collections.unmodifiableList(mechanicRepository.findAll());
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        return value;
    }

}

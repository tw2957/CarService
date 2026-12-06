package com.carservice.service;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.ClientNotFoundException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Transactional(readOnly = true)
@Service
public class CarService {
    private final ClientManager clientManager;
    private final CarManager carManager;
    private final MechanicManager mechanicManager;

    public CarService(
            ClientManager clientManager,
            CarManager carManager,
            MechanicManager mechanicManager
    ) {
        this.clientManager = clientManager;
        this.carManager = carManager;
        this.mechanicManager = mechanicManager;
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
            throw new DuplicateVinException(vin);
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
        return carManager.findByVin(vin);
    }

    public Client getClient(long id) {
        return clientManager.findById(id)
                .orElseThrow(() -> new ClientNotFoundException(id));
    }

    public Car getCar(long id) {
        return carManager.findById(id)
                .orElseThrow(() -> new CarNotFoundException(id));
    }

    public Mechanic getMechanic(long id) {
        return mechanicManager.findById(id)
                .orElseThrow(() -> new MechanicNotFoundException(id));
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

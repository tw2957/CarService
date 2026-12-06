package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.ClientNotFoundException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import com.carservice.service.CarService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class CarServiceTest {
    @Mock
    private ClientManager clientManager;
    @Mock
    private CarManager carManager;
    @Mock
    private MechanicManager mechanicManager;

    private CarService service;

    @BeforeEach
    void setUp() {
        service = new CarService(clientManager, carManager, mechanicManager);
    }

    @Test
    void missingClientThrowsClientNotFoundException() {
        when(clientManager.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ClientNotFoundException.class, () -> service.getClient(1L));
    }

    @Test
    void missingCarThrowsCarNotFoundException() {
        when(carManager.findById(1L)).thenReturn(Optional.empty());

        assertThrows(CarNotFoundException.class, () -> service.getCar(1L));
    }

    @Test
    void missingMechanicThrowsMechanicNotFoundException() {
        when(mechanicManager.findById(1L)).thenReturn(Optional.empty());

        assertThrows(MechanicNotFoundException.class, () -> service.getMechanic(1L));
    }

    @Test
    void duplicateVinThrowsDuplicateVinException() {
        Client owner = new Client("Client", "+380501234567", "client@example.com");
        Car car = new Car("TESTVIN000000001", "Test", "Model", 2020, owner);
        when(carManager.existsByVin(car.getVin())).thenReturn(true);

        assertThrows(DuplicateVinException.class, () -> service.registerCar(car));
    }
}

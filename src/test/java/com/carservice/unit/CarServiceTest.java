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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
        // Given
        when(clientManager.findById(1L)).thenReturn(Optional.empty());

        // When
        ClientNotFoundException exception = assertThrows(
                ClientNotFoundException.class,
                () -> service.getClient(1L)
        );

        // Then
        assertEquals("Client #1 was not found", exception.getMessage());
    }

    @Test
    void missingCarThrowsCarNotFoundException() {
        // Given
        when(carManager.findById(1L)).thenReturn(Optional.empty());

        // When
        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> service.getCar(1L)
        );

        // Then
        assertEquals("Car #1 was not found", exception.getMessage());
    }

    @Test
    void missingMechanicThrowsMechanicNotFoundException() {
        // Given
        when(mechanicManager.findById(1L)).thenReturn(Optional.empty());

        // When
        MechanicNotFoundException exception = assertThrows(
                MechanicNotFoundException.class,
                () -> service.getMechanic(1L)
        );

        // Then
        assertEquals("Mechanic #1 was not found", exception.getMessage());
    }

    @Test
    void duplicateVinThrowsDuplicateVinException() {
        // Given
        Client owner = new Client("Client", "+380501234567", "client@example.com");
        Car car = new Car("TESTVIN000000001", "Test", "Model", 2020, owner);
        when(carManager.existsByVin(car.getVin())).thenReturn(true);

        // When
        DuplicateVinException exception = assertThrows(
                DuplicateVinException.class,
                () -> service.registerCar(car)
        );

        // Then
        assertTrue(exception.getMessage().contains(car.getVin()));
        verify(carManager, never()).save(car);
    }

    @Test
    void registerClientSavesAndReturnsTheManagerResult() {
        // Given
        Client client = TestFixtures.client();
        when(clientManager.save(client)).thenReturn(client);

        // When
        Client registeredClient = service.registerClient(client);

        // Then
        assertSame(client, registeredClient);
        verify(clientManager).save(client);
    }

    @Test
    void registerCarChecksTheVinAndOwnerBeforeSaving() {
        // Given
        Client owner = TestFixtures.client();
        TestFixtures.withId(owner, 10L);
        Car car = TestFixtures.car(owner);
        when(carManager.existsByVin(car.getVin())).thenReturn(false);
        when(clientManager.existsById(10L)).thenReturn(true);
        when(carManager.save(car)).thenReturn(car);

        // When
        Car registeredCar = service.registerCar(car);

        // Then
        assertSame(car, registeredCar);
        verify(carManager).existsByVin(car.getVin());
        verify(clientManager).existsById(10L);
        verify(carManager).save(car);
    }

    @Test
    void registerMechanicSavesAndReturnsTheManagerResult() {
        // Given
        var mechanic = TestFixtures.mechanic();
        when(mechanicManager.save(mechanic)).thenReturn(mechanic);

        // When
        var registeredMechanic = service.registerMechanic(mechanic);

        // Then
        assertSame(mechanic, registeredMechanic);
        verify(mechanicManager).save(mechanic);
    }
}

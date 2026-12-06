package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.RepairOrder;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.manager.CarManager;
import com.carservice.manager.RepairOrderManager;
import com.carservice.repository.CarRepository;
import com.carservice.repository.RepairOrderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class ManagerTest {
    @Mock
    private CarRepository carRepository;
    @Mock
    private RepairOrderRepository repairOrderRepository;

    @Test
    void carManagerNormalizesVinForLookup() {
        Car car = mock(Car.class);
        when(carRepository.findByVin("ABC123")).thenReturn(Optional.of(car));

        assertSame(car, new CarManager(carRepository).findByVin(" abc123 ").orElseThrow());
        verify(carRepository).findByVin("ABC123");
    }

    @Test
    void carManagerReturnsEmptyForBlankVin() {
        CarManager manager = new CarManager(carRepository);

        assertTrue(manager.findByVin("  ").isEmpty());
        assertFalse(manager.existsByVin(null));
        verify(carRepository, never()).findByVin(org.mockito.ArgumentMatchers.anyString());
        verify(carRepository, never()).existsByVin(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void carManagerUsesRepositoryExistsQueryWithNormalizedVin() {
        when(carRepository.existsByVin("ABC123")).thenReturn(true);

        assertTrue(new CarManager(carRepository).existsByVin(" abc123 "));
        verify(carRepository).existsByVin("ABC123");
        verify(carRepository, never()).findByVin(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void carManagerTranslatesVinUniqueConstraintViolation() {
        Car car = mock(Car.class);
        when(car.getVin()).thenReturn("ABC123");
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("duplicate key violates cars_vin_key");
        when(carRepository.save(car)).thenThrow(failure);

        DuplicateVinException exception = assertThrows(
                DuplicateVinException.class,
                () -> new CarManager(carRepository).save(car)
        );

        assertEquals("A car with VIN 'ABC123' is already registered", exception.getMessage());
        assertSame(failure, exception.getCause());
    }

    @Test
    void carManagerRethrowsOtherDataIntegrityViolations() {
        Car car = mock(Car.class);
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("violates another constraint");
        when(carRepository.save(car)).thenThrow(failure);

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> new CarManager(carRepository).save(car)
        );

        assertSame(failure, exception);
    }

    @Test
    void repairOrderManagerNormalizesVinBeforeFindingOrders() {
        List<RepairOrder> orders = List.of(mock(RepairOrder.class));
        when(repairOrderRepository.findByCarVin("ABC123")).thenReturn(orders);

        assertSame(orders, new RepairOrderManager(repairOrderRepository).findByCarVin(" abc123 "));
        verify(repairOrderRepository).findByCarVin("ABC123");
    }

    @Test
    void repairOrderManagerReturnsEmptyForBlankVin() {
        assertTrue(new RepairOrderManager(repairOrderRepository).findByCarVin(null).isEmpty());
        verify(repairOrderRepository, never()).findByCarVin(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void repairOrderManagerRejectsNullStatus() {
        RepairOrderManager manager = new RepairOrderManager(repairOrderRepository);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> manager.findByStatus(null)
        );

        assertEquals("Order status must not be null", exception.getMessage());
        verifyNoInteractions(repairOrderRepository);
    }

    @Test
    void repairOrderManagerTranslatesOptimisticLockFailureOnFlush() {
        RepairOrder order = mock(RepairOrder.class);
        when(order.getId()).thenReturn(7L);
        when(repairOrderRepository.save(order)).thenReturn(order);
        ObjectOptimisticLockingFailureException failure =
                new ObjectOptimisticLockingFailureException(RepairOrder.class, 7L);
        doThrow(failure).when(repairOrderRepository).flush();

        ConcurrentOrderUpdateException exception = assertThrows(
                ConcurrentOrderUpdateException.class,
                () -> new RepairOrderManager(repairOrderRepository).saveAndFlush(order)
        );

        assertSame(failure, exception.getCause());
        assertEquals(
                "Repair order #7 was updated by another transaction; reload it and retry",
                exception.getMessage()
        );
    }

    @Test
    void repairOrderManagerTranslatesActiveMechanicIndexViolation() {
        RepairOrder order = mock(RepairOrder.class);
        when(repairOrderRepository.save(order)).thenReturn(order);
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "duplicate key violates uq_repair_orders_mechanic_in_progress"
        );
        doThrow(failure).when(repairOrderRepository).flush();

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new RepairOrderManager(repairOrderRepository).saveAndFlush(order)
        );

        assertEquals("Mechanic is already busy", exception.getMessage());
        assertSame(failure, exception.getCause());
    }

    @Test
    void repairOrderManagerRethrowsOtherDataIntegrityViolations() {
        RepairOrder order = mock(RepairOrder.class);
        when(repairOrderRepository.save(order)).thenReturn(order);
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("duplicate key violates another constraint");
        doThrow(failure).when(repairOrderRepository).flush();

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> new RepairOrderManager(repairOrderRepository).saveAndFlush(order)
        );

        assertSame(failure, exception);
    }
}

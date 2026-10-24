package com.carservice;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.repository.memory.InMemoryRepairOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRepairOrderRepositoryTest {
    private InMemoryRepairOrderRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRepairOrderRepository();
    }

    @Test
    void nextIdReturnsIncreasingUniqueIds() {
        // Given
        long firstId = repository.nextId();

        // When
        long secondId = repository.nextId();
        long thirdId = repository.nextId();

        // Then
        assertTrue(firstId < secondId);
        assertTrue(secondId < thirdId);
        assertEquals(3, List.of(firstId, secondId, thirdId).stream().distinct().count());
    }

    @Test
    void saveThenFindByIdReturnsTheSameOrder() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);

        // When
        RepairOrder saved = repository.save(order);
        Optional<RepairOrder> found = repository.findById(1L);

        // Then
        assertSame(order, saved);
        assertTrue(found.isPresent());
        assertSame(order, found.orElseThrow());
    }

    @Test
    void findByIdOfUnknownOrderReturnsEmptyOptional() {
        // Given
        long unknownId = 9999L;

        // When
        Optional<RepairOrder> found = repository.findById(unknownId);

        // Then
        assertTrue(found.isEmpty());
    }

    @Test
    void saveNullThrowsIllegalArgumentException() {
        // Given
        RepairOrder order = null;

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.save(order)
        );

        // Then
        assertEquals("Repair order must not be null", exception.getMessage());
    }

    @Test
    void savingEditedOrderReplacesItWithoutChangingRepositorySize() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        repository.save(order);

        // When
        order.diagnose();
        repository.save(order);
        RepairOrder found = repository.findById(1L).orElseThrow();

        // Then
        assertEquals(OrderStatus.DIAGNOSED, found.getStatus());
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void findAllPreservesInsertionOrderAndReturnsModifiableCopy() {
        // Given
        RepairOrder first = TestFixtures.order(1L, OrderPriority.NORMAL);
        RepairOrder second = TestFixtures.order(2L, OrderPriority.URGENT);
        repository.save(first);
        repository.save(second);

        // When
        List<RepairOrder> result = repository.findAll();
        result.clear();

        // Then
        assertEquals(List.of(first, second), repository.findAll());
        assertFalse(result == repository.findAll());
    }

    @Test
    void findByStatusReturnsOnlyMatchesEmptyForNoneAndRejectsNull() {
        // Given
        RepairOrder created = TestFixtures.order(1L, OrderPriority.NORMAL);
        RepairOrder diagnosed = TestFixtures.order(2L, OrderPriority.NORMAL);
        diagnosed.diagnose();
        repository.save(created);
        repository.save(diagnosed);

        // When
        List<RepairOrder> diagnosedOrders = repository.findByStatus(OrderStatus.DIAGNOSED);
        List<RepairOrder> completedOrders = repository.findByStatus(OrderStatus.COMPLETED);
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.findByStatus(null)
        );

        // Then
        assertEquals(List.of(diagnosed), diagnosedOrders);
        assertTrue(completedOrders.isEmpty());
        assertEquals("Order status must not be null", exception.getMessage());
    }

    @Test
    void findByCarVinIgnoresCaseAndSurroundingSpaces() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        repository.save(order);

        // When
        List<RepairOrder> found = repository.findByCarVin("  testvin000000001  ");

        // Then
        assertEquals(List.of(order), found);
    }
}

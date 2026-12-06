package com.carservice.unit;

import com.carservice.domain.Client;
import com.carservice.domain.Car;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class RepairOrderBaseTotalTest {

    @Test
    void orderWithoutJobsHasZeroBaseTotal() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);

        // When
        BigDecimal total = order.calculateBaseTotal();

        // Then
        assertEquals(new BigDecimal("0.00"), total);
    }

    @Test
    void oneJobContributesPartsAndLaborToBaseTotal() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        order.addJob(TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00")));

        // When
        BigDecimal parts = order.calculatePartsSubtotal();
        BigDecimal labor = order.calculateLaborSubtotal();
        BigDecimal total = order.calculateBaseTotal();

        // Then
        assertEquals(new BigDecimal("35.00"), parts);
        assertEquals(new BigDecimal("80.00"), labor);
        assertEquals(new BigDecimal("115.00"), total);
    }

    @Test
    void twoStandardJobsHaveExpectedPartsLaborAndBaseTotals() {
        // Given
        RepairOrder order = TestFixtures.orderWithTwoStandardJobs();

        // When
        BigDecimal parts = order.calculatePartsSubtotal();
        BigDecimal labor = order.calculateLaborSubtotal();
        BigDecimal total = order.calculateBaseTotal();

        // Then
        assertEquals(new BigDecimal("155.50"), parts);
        assertEquals(new BigDecimal("125.00"), labor);
        assertEquals(new BigDecimal("280.50"), total);
    }

    @Test
    void zeroCostJobDoesNotChangeZeroBaseTotal() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        order.addJob(TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));

        // When
        BigDecimal total = order.calculateBaseTotal();

        // Then
        assertEquals(new BigDecimal("0.00"), total);
    }

    @Test
    void baseTotalDoesNotDependOnPriorityOrClientDiscount() {
        // Given
        Client corporateClient = TestFixtures.corporateClient(
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        Car corporateCar = TestFixtures.car(corporateClient);
        RepairOrder normalOrder = new RepairOrder(corporateCar, OrderPriority.NORMAL, Clock.systemUTC().instant());
        RepairOrder urgentOrder = new RepairOrder(corporateCar, OrderPriority.URGENT, Clock.systemUTC().instant());
        RepairJob normalJob = TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00"));
        RepairJob urgentJob = TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00"));
        normalOrder.addJob(normalJob);
        urgentOrder.addJob(urgentJob);

        // When
        BigDecimal normalTotal = normalOrder.calculateBaseTotal();
        BigDecimal urgentTotal = urgentOrder.calculateBaseTotal();

        // Then
        assertEquals(new BigDecimal("115.00"), normalTotal);
        assertEquals(normalTotal, urgentTotal);
    }
}

package com.carservice;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;

import java.math.BigDecimal;

public final class TestFixtures {

    private TestFixtures() {
    }

    public static Client client() {
        return new Client(
                1L,
                "Test Client",
                "+380501234567",
                "test@example.com"
        );
    }

    public static CorporateClient corporateClient(
            BigDecimal laborPercent,
            BigDecimal partsPercent
    ) {
        return new CorporateClient(
                2L,
                "Corporate Contact",
                "+380671234567",
                "corporate@example.com",
                "Test Corporation",
                new ClientDiscount(laborPercent, partsPercent)
        );
    }

    public static Car car(Client owner) {
        return new Car(
                "TESTVIN000000001",
                "Test",
                "Model",
                2020,
                owner
        );
    }

    public static Mechanic mechanic() {
        return new Mechanic(1L, "Test Mechanic", "General");
    }

    public static RepairJob job(BigDecimal parts, BigDecimal labor) {
        return new RepairJob("Test repair job", parts, labor);
    }

    public static RepairOrder order(long id, OrderPriority priority) {
        return new RepairOrder(id, car(client()), priority);
    }

    public static RepairOrder orderWithTwoStandardJobs() {
        RepairOrder order = order(1L, OrderPriority.NORMAL);
        order.addJob(job(new BigDecimal("35.00"), new BigDecimal("80.00")));
        order.addJob(job(new BigDecimal("120.50"), new BigDecimal("45.00")));
        return order;
    }
}

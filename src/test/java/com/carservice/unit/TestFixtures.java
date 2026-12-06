package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;

import java.math.BigDecimal;
import java.time.Clock;

public final class TestFixtures {

    private TestFixtures() {
    }

    static <T> T withId(T entity, long id) {
        java.lang.reflect.Field field = null;
        for (Class<?> type = entity.getClass(); type != null && field == null; type = type.getSuperclass()) {
            try {
                field = type.getDeclaredField("id");
            } catch (NoSuchFieldException ignored) {
            }
        }
        if (field == null) {
            throw new IllegalStateException("Could not find test entity id field");
        }
        try {
            field.setAccessible(true);
            field.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign test entity id", exception);
        }
    }

    public static Client client() {
        return new Client(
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
        return new Mechanic("Test Mechanic", "General");
    }

    public static RepairJob job(BigDecimal parts, BigDecimal labor) {
        return new RepairJob("Test repair job", labor, parts);
    }

    public static RepairOrder order(long ignoredId, OrderPriority priority) {
        return new RepairOrder(car(client()), priority, Clock.systemUTC().instant());
    }

    public static RepairOrder orderWithTwoStandardJobs() {
        RepairOrder order = order(1L, OrderPriority.NORMAL);
        order.addJob(job(new BigDecimal("35.00"), new BigDecimal("80.00")));
        order.addJob(job(new BigDecimal("120.50"), new BigDecimal("45.00")));
        return order;
    }
}

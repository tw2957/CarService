package com.carservice;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.repository.CarRepository;
import com.carservice.service.CarService;
import com.carservice.service.OrderNotFoundException;
import com.carservice.service.RepairOrderService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class PostgresIntegrationTest {
    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CarService carService;

    @Autowired
    private RepairOrderService orderService;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM repair_jobs");
        jdbcTemplate.update("DELETE FROM repair_orders");
        jdbcTemplate.update("DELETE FROM cars");
        jdbcTemplate.update("DELETE FROM mechanics");
        jdbcTemplate.update("DELETE FROM clients");
    }

    @Test
    void savesAndReloadsOrderWithJobsStatusAndMechanicFromPostgres() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        RepairOrder order = orderService.addJobs(testOrder.order().getId(), List.of(
                jobRequest("Diagnostics", "40.00", "30.00"),
                jobRequest("Repair", "60.00", "90.00")
        ));
        orderService.diagnose(order.getId());
        orderService.approve(order.getId());
        orderService.assignMechanic(order.getId(), testOrder.mechanic().getId());
        Long orderId = order.getId();

        // When
        transactionTemplate.executeWithoutResult(status -> entityManager.clear());
        transactionTemplate.executeWithoutResult(status -> {
            RepairOrder reloaded = orderService.getOrder(orderId);

            // Then
            assertEquals(OrderStatus.APPROVED, reloaded.getStatus());
            assertEquals(2, reloaded.getJobs().size());
            assertEquals("Diagnostics", reloaded.getJobs().get(0).getDescription());
            assertEquals(testOrder.mechanic().getId(), reloaded.getMechanic().getId());
        });
    }

    @Test
    void rejectsDuplicateVinThroughServiceAndPostgresConstraint() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Car duplicateVinCar = new Car(
                testOrder.car().getVin(),
                "Other",
                "Model",
                2022,
                testOrder.client()
        );

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> carService.registerCar(duplicateVinCar));
        assertThrows(DataIntegrityViolationException.class, () -> carRepository.save(duplicateVinCar));
    }

    @Test
    void completePersistsCompletedStatusFinalPriceAndCompletionTimeTogether() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        RepairOrder order = orderService.addJob(
                testOrder.order().getId(),
                new com.carservice.domain.RepairJob(
                        "Completed repair",
                        new BigDecimal("100.00"),
                        new BigDecimal("50.00")
                )
        );
        orderService.diagnose(order.getId());
        orderService.approve(order.getId());
        orderService.assignMechanic(order.getId(), testOrder.mechanic().getId());
        orderService.startProgress(order.getId());
        Long jobId = orderService.getOrder(order.getId()).getJobs().get(0).getId();
        orderService.completeJob(order.getId(), jobId);

        // When
        RepairOrder completed = orderService.complete(order.getId());
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM repair_orders WHERE id = ?",
                String.class,
                order.getId()
        );
        BigDecimal finalPrice = jdbcTemplate.queryForObject(
                "SELECT final_price FROM repair_orders WHERE id = ?",
                BigDecimal.class,
                order.getId()
        );
        Boolean completedAtPresent = jdbcTemplate.queryForObject(
                "SELECT completed_at IS NOT NULL FROM repair_orders WHERE id = ?",
                Boolean.class,
                order.getId()
        );

        // Then
        assertEquals(OrderStatus.COMPLETED, completed.getStatus());
        assertEquals("COMPLETED", status);
        assertNotNull(completed.getFinalPrice());
        assertEquals(0, completed.getFinalPrice().compareTo(finalPrice));
        assertNotNull(completed.getCompletedAt());
        assertTrue(completedAtPresent);
    }

    @Test
    void completeWithUnfinishedJobsLeavesDatabaseOrderUnchanged() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        RepairOrder order = orderService.addJob(
                testOrder.order().getId(),
                new com.carservice.domain.RepairJob(
                        "Unfinished repair",
                        new BigDecimal("100.00"),
                        new BigDecimal("50.00")
                )
        );
        orderService.diagnose(order.getId());
        orderService.approve(order.getId());
        orderService.assignMechanic(order.getId(), testOrder.mechanic().getId());
        orderService.startProgress(order.getId());

        // When
        assertThrows(IllegalStateException.class, () -> orderService.complete(order.getId()));

        // Then
        assertEquals(
                "IN_PROGRESS",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM repair_orders WHERE id = ?",
                        String.class,
                        order.getId()
                )
        );
        assertNull(jdbcTemplate.queryForObject(
                "SELECT final_price FROM repair_orders WHERE id = ?",
                BigDecimal.class,
                order.getId()
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT completed_at FROM repair_orders WHERE id = ?",
                java.time.OffsetDateTime.class,
                order.getId()
        ));
    }

    @Test
    void addJobsWithInvalidThirdRequestPersistsNoneOfTheBatch() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        List<RepairOrderService.JobRequest> requests = List.of(
                jobRequest("First valid job", "10.00", "10.00"),
                jobRequest("Second valid job", "20.00", "20.00"),
                jobRequest("Invalid third job", "-1.00", "0.00")
        );

        // When
        assertThrows(IllegalArgumentException.class, () -> orderService.addJobs(orderId, requests));

        // Then
        Integer savedJobCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_jobs WHERE repair_order_id = ?",
                Integer.class,
                orderId
        );
        assertEquals(0, savedJobCount);
    }

    @Test
    void getOrderThrowsNotFoundForUnknownId() {
        // Given
        long missingOrderId = Long.MAX_VALUE;

        // When / Then
        assertThrows(OrderNotFoundException.class, () -> orderService.getOrder(missingOrderId));
    }

    @Test
    void concurrentUpdatesRejectTheSecondTransactionAndKeepTheFirstChange() throws Exception {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        CountDownLatch bothTransactionsLoaded = new CountDownLatch(2);
        CountDownLatch firstTransactionCommitted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> firstTransaction = executor.submit(() -> {
                transactionTemplate.executeWithoutResult(status -> {
                    RepairOrder order = entityManager.find(RepairOrder.class, orderId);
                    order.diagnose();
                    bothTransactionsLoaded.countDown();
                    awaitConcurrentTransaction(bothTransactionsLoaded);
                });
                firstTransactionCommitted.countDown();
            });
            Future<?> secondTransaction = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {
                        RepairOrder order = entityManager.find(RepairOrder.class, orderId);
                        order.cancel();
                        bothTransactionsLoaded.countDown();
                        awaitConcurrentTransaction(firstTransactionCommitted);
                    })
            );

            // When
            firstTransaction.get(15, TimeUnit.SECONDS);
            ExecutionException conflict = assertThrows(
                    ExecutionException.class,
                    () -> secondTransaction.get(15, TimeUnit.SECONDS)
            );

            // Then
            assertInstanceOf(ObjectOptimisticLockingFailureException.class, conflict.getCause());
            assertEquals(
                    "DIAGNOSED",
                    jdbcTemplate.queryForObject(
                            "SELECT status FROM repair_orders WHERE id = ?",
                            String.class,
                            orderId
                    )
            );
            assertEquals(
                    1L,
                    jdbcTemplate.queryForObject(
                            "SELECT version FROM repair_orders WHERE id = ?",
                            Long.class,
                            orderId
                    )
            );
        } finally {
            executor.shutdownNow();
        }
    }

    private static void awaitConcurrentTransaction(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out synchronizing concurrent transactions");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while synchronizing concurrent transactions", exception);
        }
    }

    private TestOrder createOrder(OrderPriority priority) {
        String suffix = UUID.randomUUID().toString();
        Client client = carService.registerClient(new Client(
                "Integration Client " + suffix,
                "+380501234567",
                suffix + "@example.com"
        ));
        Car car = carService.registerCar(new Car(
                "IT" + suffix.replace("-", "").substring(0, 15).toUpperCase(),
                "Test",
                "Vehicle",
                2022,
                client
        ));
        Mechanic mechanic = carService.registerMechanic(
                new Mechanic("Integration Mechanic " + suffix, "General")
        );
        RepairOrder order = orderService.createOrder(car.getVin(), priority);
        return new TestOrder(client, car, mechanic, order);
    }

    private static RepairOrderService.JobRequest jobRequest(
            String description,
            String laborCost,
            String partsCost
    ) {
        return new RepairOrderService.JobRequest(
                description,
                new BigDecimal(laborCost),
                new BigDecimal(partsCost)
        );
    }

    private record TestOrder(Client client, Car car, Mechanic mechanic, RepairOrder order) {
    }
}

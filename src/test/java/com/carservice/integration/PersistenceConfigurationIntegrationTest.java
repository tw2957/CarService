package com.carservice.integration;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.pricing.UrgentSurchargeRule;
import com.carservice.repository.CarRepository;
import com.carservice.repository.ClientOrderTotal;
import com.carservice.repository.ClientRepository;
import com.carservice.repository.MechanicRepository;
import com.carservice.repository.OrderStatusCount;
import com.carservice.repository.RepairOrderRepository;
import com.carservice.service.CarService;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.manager.CarManager;
import com.carservice.service.RepairOrderService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class PersistenceConfigurationIntegrationTest extends AbstractIsolatedDatabaseTest {
    private final JdbcTemplate jdbcTemplate;
    private final CarService carService;
    private final CarManager carManager;
    private final RepairOrderService orderService;
    private final PricingRuleEngine pricingRuleEngine;
    private final CarRepository carRepository;
    private final ClientRepository clientRepository;
    private final MechanicRepository mechanicJpaRepository;
    private final RepairOrderRepository jpaRepairOrderRepository;
    private final TransactionTemplate transactionTemplate;
    private final EntityManager entityManager;

    @Autowired
    PersistenceConfigurationIntegrationTest(
            JdbcTemplate jdbcTemplate,
            CarService carService,
            CarManager carManager,
            RepairOrderService orderService,
            PricingRuleEngine pricingRuleEngine,
            CarRepository carRepository,
            ClientRepository clientRepository,
            MechanicRepository mechanicJpaRepository,
            RepairOrderRepository jpaRepairOrderRepository,
            TransactionTemplate transactionTemplate,
            EntityManager entityManager
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.carService = carService;
        this.carManager = carManager;
        this.orderService = orderService;
        this.pricingRuleEngine = pricingRuleEngine;
        this.carRepository = carRepository;
        this.clientRepository = clientRepository;
        this.mechanicJpaRepository = mechanicJpaRepository;
        this.jpaRepairOrderRepository = jpaRepairOrderRepository;
        this.transactionTemplate = transactionTemplate;
        this.entityManager = entityManager;
    }

    @Test
    void savesAndReloadsOrderWithJobsStatusAndMechanicFromDatabase() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        List<RepairJob> jobs = orderService.addJobs(orderId, List.of(
                jobRequest("Diagnostics", "40.00", "30.00"),
                jobRequest("Repair", "60.00", "90.00")
        ));
        assertTrue(jobs.stream().allMatch(job -> job.getId() != null));
        orderService.diagnose(orderId);
        orderService.approve(orderId);
        orderService.assignMechanic(orderId, testOrder.mechanic().getId());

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
    void addJobsReturnsOnlyThePersistedJobsFromThatBatch() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        RepairJob existingJob = orderService.addJob(
                orderId,
                new RepairJob("Existing job", new BigDecimal("10.00"), new BigDecimal("5.00"))
        );

        // When
        List<RepairJob> createdJobs = orderService.addJobs(orderId, List.of(
                jobRequest("Batch job one", "20.00", "10.00"),
                jobRequest("Batch job two", "30.00", "15.00")
        ));

        // Then
        assertEquals(2, createdJobs.size());
        assertEquals(List.of("Batch job one", "Batch job two"),
                createdJobs.stream().map(RepairJob::getDescription).toList());
        assertTrue(createdJobs.stream().allMatch(job ->
                job.getId() != null && !job.getId().equals(existingJob.getId())));
    }

    @Test
    void rejectsDuplicateVinThroughService() {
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
        assertThrows(DuplicateVinException.class, () -> carService.registerCar(duplicateVinCar));
        assertThrows(DuplicateVinException.class, () -> carManager.save(duplicateVinCar));
    }

    @Test
    void serviceFindersLoadResponseAssociationsOutsideTransactions() {
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        orderService.addJobs(
                orderId,
                List.of(jobRequest("Detached read", "30.00", "20.00"))
        );
        orderService.assignMechanic(orderId, testOrder.mechanic().getId());

        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        RepairOrder order = orderService.getOrder(orderId);
        Car car = carService.getCar(testOrder.car().getId());
        Client client = carService.getClient(testOrder.client().getId());
        Mechanic mechanic = carService.getMechanic(testOrder.mechanic().getId());
        Car carByVin = carService.findCarByVin(testOrder.car().getVin()).orElseThrow();
        RepairOrder orderByStatus = orderService.findByStatus(OrderStatus.CREATED).stream()
                .findFirst()
                .orElseThrow();
        RepairOrder orderByVin = orderService.findByCarVin(testOrder.car().getVin()).stream()
                .findFirst()
                .orElseThrow();

        assertEquals(testOrder.car().getVin(), order.getCar().getVin());
        assertEquals(testOrder.mechanic().getName(), order.getMechanic().getName());
        assertEquals("Detached read", orderService.getJobs(order.getId()).get(0).getDescription());
        assertEquals(order.getJobs().get(0).getId(), orderService.getJob(
                order.getId(),
                order.getJobs().get(0).getId()
        ).getId());
        assertEquals(testOrder.client().getName(), car.getOwner().getName());
        assertEquals(testOrder.client().getName(), client.getName());
        assertEquals(testOrder.mechanic().getName(), mechanic.getName());
        assertEquals(testOrder.client().getName(), carByVin.getOwner().getName());
        assertEquals(testOrder.mechanic().getName(), orderByStatus.getMechanic().getName());
        assertEquals(testOrder.client().getName(), orderByStatus.getCar().getOwner().getName());
        assertEquals("Detached read", orderByStatus.getJobs().get(0).getDescription());
        assertEquals(testOrder.car().getVin(), orderByVin.getCar().getVin());
        assertEquals(testOrder.mechanic().getName(), orderByVin.getMechanic().getName());
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
    }

    @Test
    void injectedPricingRulesFollowTheContractForUrgentCorporateOrder() {
        Client client = carService.registerClient(new CorporateClient(
                "Pricing Contact",
                "+380501234567",
                "pricing@example.com",
                "Pricing Corporation",
                new ClientDiscount(new BigDecimal("15"), new BigDecimal("10"))
        ));
        Car car = carService.registerCar(new Car(
                "PRICE" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(),
                "Test",
                "Vehicle",
                2022,
                client
        ));
        RepairOrder order = orderService.createOrder(car.getVin(), OrderPriority.URGENT);
        orderService.addJob(
                order.getId(),
                new RepairJob(
                        "Pricing work",
                        new BigDecimal("60.03"),
                        new BigDecimal("40.00")
                )
        );
        order = orderService.getOrder(order.getId());
        PriceBreakdown base = new PriceBreakdown(
                order.calculatePartsSubtotal(),
                order.calculateLaborSubtotal()
        );
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingRuleEngine expectedEngine = new PricingRuleEngine(
                List.of(new UrgentSurchargeRule(), new ClientDiscountRule()),
                new BigDecimal("50.00")
        );
        BigDecimal expectedPrice = expectedEngine.calculate(base, context);

        assertEquals(new BigDecimal("97.23"), expectedPrice);
        assertEquals(expectedPrice, pricingRuleEngine.calculate(base, context));
        assertEquals(expectedPrice, orderService.calculateFinalPrice(order.getId()));
    }

    @Test
    void activeMechanicIndexRejectsSecondInProgressOrder() {
        TestOrder first = createOrder(OrderPriority.NORMAL);
        TestOrder second = createOrder(OrderPriority.NORMAL);
        Long activeOrderId = first.order().getId();
        orderService.addJobs(
                activeOrderId,
                List.of(jobRequest("Active job", "50.00", "25.00"))
        );
        orderService.diagnose(activeOrderId);
        orderService.approve(activeOrderId);
        orderService.assignMechanic(activeOrderId, first.mechanic().getId());
        orderService.startProgress(activeOrderId);

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("""
                        INSERT INTO repair_orders (car_id, priority, status, mechanic_id, created_at)
                        VALUES (?, 'NORMAL', 'IN_PROGRESS', ?, CURRENT_TIMESTAMP)
                        """, second.car().getId(), first.mechanic().getId())
        );

        assertTrue(exception.getMessage().contains("uq_repair_orders_mechanic_in_progress"));
    }

    @Test
    void completePersistsCompletedStatusFinalPriceAndCompletionTimeTogether() {
        // Given
        TestOrder testOrder = createOrder(OrderPriority.NORMAL);
        Long orderId = testOrder.order().getId();
        orderService.addJob(
                orderId,
                new RepairJob(
                        "Completed repair",
                        new BigDecimal("50.00"),
                        new BigDecimal("100.00")
                )
        );
        orderService.diagnose(orderId);
        orderService.approve(orderId);
        orderService.assignMechanic(orderId, testOrder.mechanic().getId());
        orderService.startProgress(orderId);
        Long jobId = orderService.getOrder(orderId).getJobs().get(0).getId();
        orderService.completeJob(orderId, jobId);

        // When
        RepairOrder completed = orderService.complete(orderId);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM repair_orders WHERE id = ?",
                String.class,
                orderId
        );
        BigDecimal finalPrice = jdbcTemplate.queryForObject(
                "SELECT final_price FROM repair_orders WHERE id = ?",
                BigDecimal.class,
                orderId
        );
        Boolean completedAtPresent = jdbcTemplate.queryForObject(
                "SELECT completed_at IS NOT NULL FROM repair_orders WHERE id = ?",
                Boolean.class,
                orderId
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
        Long orderId = testOrder.order().getId();
        orderService.addJob(
                orderId,
                new RepairJob(
                        "Unfinished repair",
                        new BigDecimal("50.00"),
                        new BigDecimal("100.00")
                )
        );
        orderService.diagnose(orderId);
        orderService.approve(orderId);
        orderService.assignMechanic(orderId, testOrder.mechanic().getId());
        orderService.startProgress(orderId);
        OrderSnapshot before = orderSnapshot(orderId);

        // When
        assertThrows(IllegalStateException.class, () -> orderService.complete(orderId));

        // Then
        assertEquals("IN_PROGRESS", before.status());
        assertEquals(before, orderSnapshot(orderId));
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
        OrderSnapshot before = orderSnapshot(orderId);

        // When
        assertThrows(IllegalArgumentException.class, () -> orderService.addJobs(orderId, requests));

        // Then
        assertEquals(0, before.jobCount());
        assertEquals(before, orderSnapshot(orderId));
    }

    @Test
    void getOrderThrowsNotFoundForUnknownId() {
        // Given
        long missingOrderId = Long.MAX_VALUE;

        // When / Then
        assertThrows(OrderNotFoundException.class, () -> orderService.complete(missingOrderId));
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

    @Test
    void explicitJpqlAndNativeQueriesReturnExpectedRowsAndReports() {
        // Given
        TestOrder completed = createOrder(OrderPriority.NORMAL);
        Long completedOrderId = completed.order().getId();
        orderService.addJobs(
                completedOrderId,
                List.of(jobRequest("Reportable work", "30.00", "20.00"))
        );
        orderService.diagnose(completedOrderId);
        orderService.approve(completedOrderId);
        orderService.assignMechanic(completedOrderId, completed.mechanic().getId());
        orderService.startProgress(completedOrderId);
        orderService.completeJob(
                completedOrderId,
                orderService.getOrder(completedOrderId).getJobs().get(0).getId()
        );
        orderService.complete(completedOrderId);

        TestOrder created = createOrder(OrderPriority.NORMAL);

        // When / Then: explicit JPQL entity queries
        assertTrue(carRepository.findById(completed.car().getId()).isPresent());
        assertTrue(carRepository.findByVin(completed.car().getVin()).isPresent());
        assertEquals(2, carRepository.findAll().size());

        assertTrue(clientRepository.findById(completed.client().getId()).isPresent());
        assertEquals(2, clientRepository.findAll().size());

        assertTrue(mechanicJpaRepository.findById(completed.mechanic().getId()).isPresent());
        assertEquals(2, mechanicJpaRepository.findAll().size());

        assertTrue(jpaRepairOrderRepository.findById(completedOrderId).isPresent());
        assertEquals(2, jpaRepairOrderRepository.findAll().size());
        assertEquals(1, jpaRepairOrderRepository.findByStatus(OrderStatus.COMPLETED).size());
        assertEquals(1, jpaRepairOrderRepository.findByStatus(OrderStatus.CREATED).size());
        assertEquals(1, jpaRepairOrderRepository.findByCarVin(completed.car().getVin()).size());

        // Then: native SQL reports
        OrderStatusCount completedCount = jpaRepairOrderRepository.reportOrderCountsByStatus().stream()
                .filter(row -> OrderStatus.COMPLETED.name().equals(row.getStatus()))
                .findFirst()
                .orElseThrow();
        assertEquals(1L, completedCount.getOrderCount());

        ClientOrderTotal completedTotal = jpaRepairOrderRepository.reportTotalFinalPriceByClient().stream()
                .filter(row -> row.getClientId().equals(completed.client().getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(0, new BigDecimal("50.00").compareTo(completedTotal.getTotalFinalPrice()));

        ClientOrderTotal createdTotal = jpaRepairOrderRepository.reportTotalFinalPriceByClient().stream()
                .filter(row -> row.getClientId().equals(created.client().getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(createdTotal.getTotalFinalPrice()));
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

    private OrderSnapshot orderSnapshot(long orderId) {
        return jdbcTemplate.queryForObject("""
                SELECT ro.status,
                       ro.version,
                       ro.final_price,
                       ro.completed_at IS NOT NULL AS "completedAtPresent",
                       (SELECT COUNT(*) FROM repair_jobs job WHERE job.repair_order_id = ro.id) AS "jobCount"
                FROM repair_orders ro
                WHERE ro.id = ?
                """, (resultSet, rowNumber) -> new OrderSnapshot(
                resultSet.getString("status"),
                resultSet.getLong("version"),
                resultSet.getBigDecimal("final_price"),
                resultSet.getBoolean("completedAtPresent"),
                resultSet.getInt("jobCount")
        ), orderId);
    }

    private record OrderSnapshot(
            String status,
            long version,
            BigDecimal finalPrice,
            boolean completedAtPresent,
            int jobCount
    ) {
    }

    private record TestOrder(Client client, Car car, Mechanic mechanic, RepairOrder order) {
    }
}

package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.pricing.UrgentSurchargeRule;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import com.carservice.manager.RepairOrderManager;
import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.exception.RepairJobNotFoundException;
import com.carservice.service.CarService;
import com.carservice.service.RepairOrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@Tag("unit")
class RepairOrderServiceTest {
    private static void setJobId(RepairJob job, long id) {
        try {
            java.lang.reflect.Field field = RepairJob.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign test repair job id", exception);
        }
    }

    private enum Operation {
        DIAGNOSE,
        APPROVE,
        START,
        COMPLETE,
        CANCEL
    }

    private enum Modification {
        ADD_JOB,
        ASSIGN_MECHANIC,
        COMPLETE_JOB,
        CANCEL
    }

    @ExtendWith(MockitoExtension.class)
    @Nested
    class ManagerInteractionTests {
        @Mock
        private RepairOrderManager repairOrderManager;
        @Mock
        private ClientManager clientManager;
        @Mock
        private CarManager carManager;
        @Mock
        private MechanicManager mechanicManager;
        private CarService carService;
        private RepairOrderService service;
        private final Clock clock = Clock.fixed(
                Instant.parse("2025-01-02T03:04:05Z"),
                ZoneOffset.UTC
        );

        @BeforeEach
        void setUp() {
            carService = new CarService(clientManager, carManager, mechanicManager);
            service = new RepairOrderService(
                    repairOrderManager, carManager, calculator("0.00"), mechanicManager, clock
            );
        }

        @Test
        void createOrderWithRegisteredVinUsesNextIdAndSavesOnce() {
            // Given
            Client client = TestFixtures.client();
            Car car = TestFixtures.car(client);
            when(clientManager.save(client)).thenReturn(client);
            carService.registerClient(client);
            TestFixtures.withId(client, 1L);
            when(clientManager.existsById(1L)).thenReturn(true);
            when(carManager.existsByVin(car.getVin())).thenReturn(false);
            when(carManager.save(car)).thenReturn(car);
            carService.registerCar(car);
            when(carManager.findByVin(car.getVin())).thenReturn(Optional.of(car));
            when(repairOrderManager.saveAndFlush(any(RepairOrder.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            RepairOrder result = service.createOrder(car.getVin(), OrderPriority.NORMAL);

            // Then
            assertNull(result.getId());
            assertEquals(Instant.parse("2025-01-02T03:04:05Z"), result.getCreatedAt());
            verify(repairOrderManager).saveAndFlush(result);
        }

        @Test
        void createOrderWithUnregisteredVinThrowsAndNeverSaves() {
            // Given

            // When
            CarNotFoundException exception = assertThrows(
                    CarNotFoundException.class,
                    () -> service.createOrder("UNKNOWN", OrderPriority.NORMAL)
            );

            // Then
            assertTrue(exception.getMessage().contains("Car with VIN 'UNKNOWN' was not found"));
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void createOrderWithNullPriorityThrowsAndNeverUsesRepository() {
            // Given
            when(carManager.findByVin("UNUSED"))
                    .thenReturn(Optional.of(TestFixtures.car(TestFixtures.client())));

            // When
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.createOrder("UNUSED", null)
            );

            // Then
            assertEquals("Order priority must not be null", exception.getMessage());
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void getOrderForMissingIdThrowsOrderNotFoundException() {
            // Given
            when(repairOrderManager.findById(9999L)).thenReturn(Optional.empty());

            // When
            assertThrows(OrderNotFoundException.class, () -> service.getOrder(9999L));
        }

        @Test
        void getOrdersLoadsJobsForTheRequestedPage() {
            // Given
            Pageable pageable = PageRequest.of(0, 20);
            RepairOrder order = mock(RepairOrder.class);
            Page<RepairOrder> expectedPage = new PageImpl<>(List.of(order), pageable, 1);
            when(repairOrderManager.findPage(OrderStatus.CREATED, pageable)).thenReturn(expectedPage);

            // When
            Page<RepairOrder> page = service.getOrders(pageable, OrderStatus.CREATED);

            // Then
            assertSame(expectedPage, page);
            verify(repairOrderManager).findPage(OrderStatus.CREATED, pageable);
            verify(repairOrderManager).loadJobs(expectedPage.getContent());
        }

        @Test
        void getJobsReturnsJobsFromTheRequestedOrder() {
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob first = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            RepairJob second = TestFixtures.job(BigDecimal.TEN, BigDecimal.ONE);
            setJobId(first, 10L);
            setJobId(second, 20L);
            order.addJob(first);
            order.addJob(second);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));

            List<RepairJob> jobs = service.getJobs(1L);

            assertEquals(List.of(first, second), jobs);
        }

        @Test
        void getJobOnlyReturnsJobsBelongingToTheRequestedOrder() {
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob job = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            setJobId(job, 10L);
            order.addJob(job);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));

            assertSame(job, service.getJob(1L, 10L));
            assertThrows(RepairJobNotFoundException.class, () -> service.getJob(1L, 20L));
        }

        @Test
        void failedDomainOperationDoesNotSave() {
            // Given
            RepairOrder emptyOrder = registeredOrder(1L, OrderPriority.NORMAL);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(emptyOrder));

            // When
            assertThrows(IllegalStateException.class, () -> service.approve(1L));

            // Then
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void assignMechanicPassesRepositoryBusyStateToDomain() {
            RepairOrder order = mock(RepairOrder.class);
            Mechanic mechanic = mock(Mechanic.class);
            IllegalStateException busy = new IllegalStateException("Mechanic is already busy");
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(mechanicManager.findById(2L)).thenReturn(Optional.of(mechanic));
            when(repairOrderManager.existsByMechanicIdAndStatus(2L, OrderStatus.IN_PROGRESS))
                    .thenReturn(true);
            doThrow(busy).when(order).assignMechanic(mechanic, true);

            assertThrows(IllegalStateException.class, () -> service.assignMechanic(1L, 2L));

            verify(order).assignMechanic(mechanic, true);
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void startProgressPassesRepositoryBusyStateToDomain() {
            RepairOrder order = mock(RepairOrder.class);
            Mechanic mechanic = mock(Mechanic.class);
            when(mechanic.getId()).thenReturn(2L);
            when(order.getMechanic()).thenReturn(mechanic);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.existsByMechanicIdAndStatus(2L, OrderStatus.IN_PROGRESS))
                    .thenReturn(true);
            doThrow(new IllegalStateException("Mechanic is already busy"))
                    .when(order).startProgress(true);

            assertThrows(IllegalStateException.class, () -> service.startProgress(1L));

            verify(order).startProgress(true);
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void successfulDomainOperationSavesExactlyOnce() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.saveAndFlush(any(RepairOrder.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            RepairOrder result = service.diagnose(1L);

            // Then
            assertEquals(OrderStatus.DIAGNOSED, result.getStatus());
            verify(repairOrderManager).saveAndFlush(order);
        }

        @Test
        void completeMissingOrderThrowsAndNeverSaves() {
            // Given
            when(repairOrderManager.findById(9999L)).thenReturn(Optional.empty());

            // When
            assertThrows(OrderNotFoundException.class, () -> service.complete(9999L));

            // Then
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void completeWithIncompleteJobsNeverReloadsOrSaves() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob job = TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00"));
            order.addJob(job);
            order.diagnose();
            order.approve();
            Mechanic mechanic = TestFixtures.mechanic();
            TestFixtures.withId(mechanic, 1L);
            order.assignMechanic(mechanic, false);
            order.startProgress(false);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));

            // When
            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> service.complete(1L)
            );

            // Then
            assertEquals("All repair jobs must be completed first", exception.getMessage());
            verify(repairOrderManager, times(1)).findById(1L);
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void completeLoadsOnceCalculatesAndSavesOnce() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob job = TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00"));
            order.addJob(job);
            order.diagnose();
            order.approve();
            Mechanic mechanic = TestFixtures.mechanic();
            TestFixtures.withId(mechanic, 1L);
            order.assignMechanic(mechanic, false);
            order.startProgress(false);
            setJobId(job, 100L);
            order.completeJob(job.getId());
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.saveAndFlush(any(RepairOrder.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            RepairOrder result = service.complete(1L);

            // Then
            assertEquals(OrderStatus.COMPLETED, result.getStatus());
            assertEquals(new BigDecimal("115.00"), result.getFinalPrice());
            verify(repairOrderManager, times(1)).findById(1L);
            verify(repairOrderManager).saveAndFlush(order);
        }

        @Test
        void addJobsSuccessAddsBatchAndSavesOnce() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob existingJob = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            setJobId(existingJob, 5L);
            order.addJob(existingJob);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.saveAndFlush(any(RepairOrder.class))).thenAnswer(invocation -> {
                RepairOrder savedOrder = invocation.getArgument(0);
                setJobId(savedOrder.getJobs().get(1), 10L);
                setJobId(savedOrder.getJobs().get(2), 20L);
                return savedOrder;
            });
            List<RepairOrderService.JobRequest> requests = List.of(
                    new RepairOrderService.JobRequest(
                            "Engine diagnostics",
                            new BigDecimal("80.00"),
                            new BigDecimal("35.00")
                    ),
                    new RepairOrderService.JobRequest(
                            "Oil and filter replacement",
                            new BigDecimal("45.00"),
                            new BigDecimal("120.50")
                    )
            );

            // When
            List<RepairJob> result = service.addJobs(1L, requests);

            // Then
            assertEquals(2, result.size());
            assertEquals("Engine diagnostics", result.get(0).getDescription());
            assertEquals("Oil and filter replacement", result.get(1).getDescription());
            assertEquals(new BigDecimal("80.00"), result.get(0).getLaborCost());
            assertEquals(new BigDecimal("35.00"), result.get(0).getPartsCost());
            assertEquals(10L, result.get(0).getId());
            assertEquals(20L, result.get(1).getId());
            assertSame(order.getJobs().get(1), result.get(0));
            verify(repairOrderManager).saveAndFlush(order);
        }

        @Test
        void addJobReturnsThePersistedJob() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob existingJob = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            setJobId(existingJob, 5L);
            order.addJob(existingJob);
            RepairJob job = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.saveAndFlush(order)).thenAnswer(invocation -> {
                setJobId(job, 10L);
                return order;
            });

            // When
            RepairJob result = service.addJob(1L, job);

            // Then
            assertSame(job, result);
            assertEquals(10L, result.getId());
            verify(repairOrderManager).saveAndFlush(order);
        }

        @Test
        void completeJobReturnsTheCompletedJob() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            RepairJob job = TestFixtures.job(BigDecimal.ONE, BigDecimal.TEN);
            setJobId(job, 10L);
            order.addJob(job);
            order.diagnose();
            order.approve();
            Mechanic mechanic = TestFixtures.mechanic();
            TestFixtures.withId(mechanic, 2L);
            order.assignMechanic(mechanic, false);
            order.startProgress(false);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            when(repairOrderManager.saveAndFlush(order)).thenReturn(order);

            // When
            RepairJob result = service.completeJob(1L, 10L);

            // Then
            assertSame(job, result);
            assertTrue(result.isCompleted());
            verify(repairOrderManager).saveAndFlush(order);
        }

        @Test
        void addJobsInvalidElementThrowsAndNeverSaves() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            List<RepairOrderService.JobRequest> requests = List.of(
                    new RepairOrderService.JobRequest(
                            "Valid job",
                            new BigDecimal("10.00"),
                            new BigDecimal("5.00")
                    ),
                    new RepairOrderService.JobRequest(
                            "Invalid job",
                            new BigDecimal("-1.00"),
                            BigDecimal.ZERO
                    )
            );

            // When
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.addJobs(1L, requests)
            );

            // Then
            assertTrue(exception.getMessage().contains("must not be negative"));
            assertTrue(order.getJobs().isEmpty());
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        @Test
        void addJobsForbiddenOrderStateThrowsAndNeverSaves() {
            // Given
            RepairOrder order = registeredOrder(1L, OrderPriority.NORMAL);
            order.cancel();
            when(repairOrderManager.findById(1L)).thenReturn(Optional.of(order));
            List<RepairOrderService.JobRequest> requests = List.of(
                    new RepairOrderService.JobRequest(
                            "Valid job",
                            new BigDecimal("10.00"),
                            new BigDecimal("5.00")
                    )
            );

            // When
            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> service.addJobs(1L, requests)
            );

            // Then
            assertEquals(
                    "Completed or cancelled orders cannot be modified",
                    exception.getMessage()
            );
            assertTrue(order.getJobs().isEmpty());
            verify(repairOrderManager, never()).saveAndFlush(any());
        }

        private RepairOrder registeredOrder(long id, OrderPriority priority) {
            Client client = TestFixtures.client();
            TestFixtures.withId(client, 1L);
            Car car = TestFixtures.car(client);
            RepairOrder order = new RepairOrder(car, priority, Clock.systemUTC().instant());
            return order;
        }
    }

    static Stream<Arguments> lifecycleTransitions() {
        return Stream.of(
                Arguments.of(OrderStatus.CREATED, Operation.DIAGNOSE, true),
                Arguments.of(OrderStatus.CREATED, Operation.APPROVE, false),
                Arguments.of(OrderStatus.CREATED, Operation.START, false),
                Arguments.of(OrderStatus.CREATED, Operation.COMPLETE, false),
                Arguments.of(OrderStatus.CREATED, Operation.CANCEL, true),
                Arguments.of(OrderStatus.DIAGNOSED, Operation.DIAGNOSE, false),
                Arguments.of(OrderStatus.DIAGNOSED, Operation.APPROVE, true),
                Arguments.of(OrderStatus.DIAGNOSED, Operation.START, false),
                Arguments.of(OrderStatus.DIAGNOSED, Operation.COMPLETE, false),
                Arguments.of(OrderStatus.DIAGNOSED, Operation.CANCEL, true),
                Arguments.of(OrderStatus.APPROVED, Operation.DIAGNOSE, false),
                Arguments.of(OrderStatus.APPROVED, Operation.APPROVE, false),
                Arguments.of(OrderStatus.APPROVED, Operation.START, true),
                Arguments.of(OrderStatus.APPROVED, Operation.COMPLETE, false),
                Arguments.of(OrderStatus.APPROVED, Operation.CANCEL, true),
                Arguments.of(OrderStatus.IN_PROGRESS, Operation.DIAGNOSE, false),
                Arguments.of(OrderStatus.IN_PROGRESS, Operation.APPROVE, false),
                Arguments.of(OrderStatus.IN_PROGRESS, Operation.START, false),
                Arguments.of(OrderStatus.IN_PROGRESS, Operation.COMPLETE, true),
                Arguments.of(OrderStatus.IN_PROGRESS, Operation.CANCEL, false),
                Arguments.of(OrderStatus.COMPLETED, Operation.DIAGNOSE, false),
                Arguments.of(OrderStatus.COMPLETED, Operation.APPROVE, false),
                Arguments.of(OrderStatus.COMPLETED, Operation.START, false),
                Arguments.of(OrderStatus.COMPLETED, Operation.COMPLETE, false),
                Arguments.of(OrderStatus.COMPLETED, Operation.CANCEL, false),
                Arguments.of(OrderStatus.CANCELLED, Operation.DIAGNOSE, false),
                Arguments.of(OrderStatus.CANCELLED, Operation.APPROVE, false),
                Arguments.of(OrderStatus.CANCELLED, Operation.START, false),
                Arguments.of(OrderStatus.CANCELLED, Operation.COMPLETE, false),
                Arguments.of(OrderStatus.CANCELLED, Operation.CANCEL, false)
        );
    }

    @ParameterizedTest
    @MethodSource("lifecycleTransitions")
    void lifecycleOperationIsAllowedOnlyForItsExpectedStatus(
            OrderStatus targetStatus,
            Operation operation,
            boolean allowed
    ) {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.orderAt(targetStatus);
        fixture.prepareForOperation(order, operation);

        // When
        boolean succeeded = false;
        try {
            fixture.invoke(order, operation);
            succeeded = true;
        } catch (IllegalStateException exception) {
            // Expected for forbidden transitions.
        }

        // Then
        assertEquals(allowed, succeeded);
        if (allowed) {
            OrderStatus expectedStatus = switch (operation) {
                case DIAGNOSE -> OrderStatus.DIAGNOSED;
                case APPROVE -> OrderStatus.APPROVED;
                case START -> OrderStatus.IN_PROGRESS;
                case COMPLETE -> OrderStatus.COMPLETED;
                case CANCEL -> OrderStatus.CANCELLED;
            };
            assertEquals(expectedStatus, fixture.service.getOrder(order.getId()).getStatus());
        }
    }

    @Test
    void fullLifecycleEndsCompletedAndReleasesMechanic() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        RepairJob job = TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00"));
        fixture.service.addJob(order.getId(), job);
        fixture.service.diagnose(order.getId());
        fixture.service.approve(order.getId());
        fixture.service.assignMechanic(order.getId(), fixture.mechanic.getId());

        // When
        fixture.service.startProgress(order.getId());
        fixture.service.completeJob(order.getId(), job.getId());
        fixture.service.complete(order.getId());

        // Then
        assertEquals(OrderStatus.COMPLETED, fixture.service.getOrder(order.getId()).getStatus());
        assertFalse(fixture.repairOrderManager.existsByMechanicIdAndStatus(
                fixture.mechanic.getId(), OrderStatus.IN_PROGRESS));
    }

    @Test
    void assignMechanicStoresTheMechanicOnTheOrder() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);

        // When
        fixture.service.assignMechanic(order.getId(), fixture.mechanic.getId());

        // Then
        assertSame(fixture.mechanic, fixture.service.getOrder(order.getId()).getMechanic());
    }

    @Test
    void orderWithoutAssignedMechanicHasNullMechanic() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);

        // When
        Mechanic mechanic = fixture.service.getOrder(order.getId()).getMechanic();

        // Then
        assertNull(mechanic);
    }

    @Test
    void failedMechanicAssignmentKeepsPreviousMechanic() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        Mechanic busyMechanic = new Mechanic("Busy Mechanic", "Diagnostics");
        fixture.carService.registerMechanic(busyMechanic);
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.assignMechanic(order.getId(), fixture.mechanic.getId());
        RepairOrder otherOrder = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.addJob(otherOrder.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.TEN));
        fixture.service.diagnose(otherOrder.getId());
        fixture.service.approve(otherOrder.getId());
        fixture.service.assignMechanic(otherOrder.getId(), busyMechanic.getId());
        fixture.service.startProgress(otherOrder.getId());

        // When
        assertThrows(
                IllegalStateException.class,
                () -> fixture.service.assignMechanic(order.getId(), busyMechanic.getId())
        );

        // Then
        assertSame(fixture.mechanic, fixture.service.getOrder(order.getId()).getMechanic());
    }

    @Test
    void completeFailsWhileAnyJobIsIncomplete() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.orderReadyForProgress();
        RepairJob job = order.getJobs().get(0);
        fixture.service.startProgress(order.getId());

        // When
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> fixture.service.complete(order.getId())
        );

        // Then
        assertEquals("All repair jobs must be completed first", exception.getMessage());
        assertEquals(OrderStatus.IN_PROGRESS, fixture.service.getOrder(order.getId()).getStatus());
        assertFalse(job.isCompleted());
    }

    @Test
    void completeJobFailsWhenOrderIsNotInProgress() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        RepairJob job = TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00"));
        fixture.service.addJob(order.getId(), job);

        // When
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> fixture.service.completeJob(order.getId(), job.getId())
        );

        // Then
        assertEquals(
                "A repair job can only be completed for an in-progress order",
                exception.getMessage()
        );
        assertFalse(job.isCompleted());
    }

    @Test
    void startFailsWithoutAssignedMechanic() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00")));
        fixture.service.diagnose(order.getId());
        fixture.service.approve(order.getId());

        // When
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> fixture.service.startProgress(order.getId())
        );

        // Then
        assertEquals(
                "An order must have an assigned mechanic before starting",
                exception.getMessage()
        );
        assertEquals(OrderStatus.APPROVED, fixture.service.getOrder(order.getId()).getStatus());
    }

    @Test
    void oneMechanicCannotServeTwoInProgressOrders() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder first = fixture.orderReadyForProgress();
        RepairOrder second = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.addJob(second.getId(), TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00")));
        fixture.service.diagnose(second.getId());
        fixture.service.approve(second.getId());
        fixture.service.assignMechanic(second.getId(), fixture.mechanic.getId());

        // When
        fixture.service.startProgress(first.getId());
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> fixture.service.startProgress(second.getId())
        );

        // Then
        assertEquals("Mechanic is already busy", exception.getMessage());
        assertEquals(OrderStatus.APPROVED, fixture.service.getOrder(second.getId()).getStatus());
    }

    static Stream<Arguments> terminalOrderModifications() {
        return Stream.of(
                Arguments.of(OrderStatus.COMPLETED, Modification.ADD_JOB),
                Arguments.of(OrderStatus.COMPLETED, Modification.ASSIGN_MECHANIC),
                Arguments.of(OrderStatus.COMPLETED, Modification.COMPLETE_JOB),
                Arguments.of(OrderStatus.COMPLETED, Modification.CANCEL),
                Arguments.of(OrderStatus.CANCELLED, Modification.ADD_JOB),
                Arguments.of(OrderStatus.CANCELLED, Modification.ASSIGN_MECHANIC),
                Arguments.of(OrderStatus.CANCELLED, Modification.COMPLETE_JOB),
                Arguments.of(OrderStatus.CANCELLED, Modification.CANCEL)
        );
    }

    @ParameterizedTest
    @MethodSource("terminalOrderModifications")
    void completedAndCancelledOrdersCannotBeModified(
            OrderStatus terminalStatus,
            Modification modification
    ) {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = terminalStatus == OrderStatus.COMPLETED
                ? fixture.completedOrder()
                : fixture.createOrder(OrderPriority.NORMAL);
        if (terminalStatus == OrderStatus.CANCELLED) {
            fixture.service.cancel(order.getId());
        }
        RepairJob job = TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00"));

        // When
        if (modification == Modification.COMPLETE_JOB) {
            assertThrows(
                    RepairJobNotFoundException.class,
                    () -> fixture.invokeModification(order, modification, job)
            );
        } else {
            assertThrows(
                    IllegalStateException.class,
                    () -> fixture.invokeModification(order, modification, job)
            );
        }

        // Then
        assertEquals(terminalStatus, fixture.service.getOrder(order.getId()).getStatus());
    }

    @ParameterizedTest
    @CsvSource({
            "NORMAL, 0, 0, 280.50",
            "URGENT, 0, 0, 305.50",
            "NORMAL, 15, 10, 246.20",
            "URGENT, 15, 10, 267.45"
    })
    void calculatesBaseAndFinalPricesThroughTheService(
            OrderPriority priority,
            String laborDiscount,
            String partsDiscount,
            String expectedFinal
    ) {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        Client owner = laborDiscount.equals("0")
                ? TestFixtures.client()
                : TestFixtures.corporateClient(new BigDecimal(laborDiscount), new BigDecimal(partsDiscount));
        Car car = laborDiscount.equals("0")
                ? fixture.car
                : new Car("CORPORATEVIN000001", "Corporate", "Model", 2021, owner);
        fixture.registerClientAndCar(owner, car);
        RepairOrder order = fixture.service.createOrder(car.getVin(), priority);
        fixture.service.addJob(order.getId(), TestFixtures.job(new BigDecimal("35.00"), new BigDecimal("80.00")));
        fixture.service.addJob(order.getId(), TestFixtures.job(new BigDecimal("120.50"), new BigDecimal("45.00")));

        // When
        BigDecimal base = fixture.service.calculateBasePrice(order.getId());
        BigDecimal finalPrice = fixture.service.calculateFinalPrice(order.getId());

        // Then
        assertEquals(new BigDecimal("280.50"), base);
        assertEquals(new BigDecimal(expectedFinal), finalPrice);
    }

    @Test
    void appliesMinimumPriceThroughTheService() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, new BigDecimal("10.00")));

        // When
        BigDecimal base = fixture.service.calculateBasePrice(order.getId());
        BigDecimal finalPrice = fixture.service.calculateFinalPrice(order.getId());

        // Then
        assertEquals(new BigDecimal("10.00"), base);
        assertEquals(new BigDecimal("50.00"), finalPrice);
    }

    @Test
    void failedOperationLeavesStoredOrderAtPreviousStatus() {
        // Given
        RealServiceFixture fixture = new RealServiceFixture();
        RepairOrder order = fixture.createOrder(OrderPriority.NORMAL);
        fixture.service.diagnose(order.getId());

        // When
        assertThrows(IllegalStateException.class, () -> fixture.service.approve(order.getId()));

        // Then
        assertEquals(OrderStatus.DIAGNOSED, fixture.service.getOrder(order.getId()).getStatus());
    }

    private static PricingRuleEngine calculator(String minimumPrice) {
        return new PricingRuleEngine(
                List.of(new UrgentSurchargeRule(), new ClientDiscountRule()),
                new BigDecimal(minimumPrice)
        );
    }

    private static final class RealServiceFixture {
        private final ClientManager clientManager = mock(ClientManager.class);
        private final CarManager carManager = mock(CarManager.class);
        private final MechanicManager mechanicManager = mock(MechanicManager.class);
        private final RepairOrderManager repairOrderManager = mock(RepairOrderManager.class);
        private final Map<Long, Client> clients = new HashMap<>();
        private final Map<Long, Car> cars = new HashMap<>();
        private final Map<Long, Mechanic> mechanics = new HashMap<>();
        private final Map<Long, RepairOrder> orders = new HashMap<>();
        private long nextClientId = 1;
        private long nextCarId = 1;
        private long nextMechanicId = 1;
        private long nextOrderId = 1;
        private long nextJobId = 1;
        private final CarService carService = new CarService(clientManager, carManager, mechanicManager);
        private final RepairOrderService service = new RepairOrderService(
                repairOrderManager,
                carManager,
                calculator("50.00"),
                mechanicManager,
                Clock.systemUTC()
        );
        private final Client client = TestFixtures.client();
        private final Car car = TestFixtures.car(client);
        private final Mechanic mechanic = TestFixtures.mechanic();

        private RealServiceFixture() {
            configureManagers();
            registerClientAndCar(client, car);
            carService.registerMechanic(mechanic);
        }

        private void configureManagers() {
            when(clientManager.save(any(Client.class))).thenAnswer(invocation -> {
                Client saved = invocation.getArgument(0);
                if (saved.getId() == null) {
                    TestFixtures.withId(saved, nextClientId++);
                }
                clients.put(saved.getId(), saved);
                return saved;
            });
            when(clientManager.existsById(anyLong()))
                    .thenAnswer(invocation -> clients.containsKey(invocation.getArgument(0)));
            when(clientManager.findAll()).thenAnswer(invocation -> List.copyOf(clients.values()));

            when(carManager.save(any(Car.class))).thenAnswer(invocation -> {
                Car saved = invocation.getArgument(0);
                if (saved.getId() == null) {
                    TestFixtures.withId(saved, nextCarId++);
                }
                cars.put(saved.getId(), saved);
                return saved;
            });
            when(carManager.existsByVin(anyString())).thenAnswer(invocation -> cars.values().stream()
                    .anyMatch(existing -> existing.getVin().equals(invocation.getArgument(0))));
            when(carManager.findByVin(anyString())).thenAnswer(invocation -> cars.values().stream()
                    .filter(existing -> existing.getVin().equals(invocation.getArgument(0)))
                    .findFirst());
            when(carManager.findAll()).thenAnswer(invocation -> List.copyOf(cars.values()));

            when(mechanicManager.save(any(Mechanic.class))).thenAnswer(invocation -> {
                Mechanic saved = invocation.getArgument(0);
                if (saved.getId() == null) {
                    TestFixtures.withId(saved, nextMechanicId++);
                }
                mechanics.put(saved.getId(), saved);
                return saved;
            });
            when(mechanicManager.existsById(anyLong()))
                    .thenAnswer(invocation -> mechanics.containsKey(invocation.getArgument(0)));
            when(mechanicManager.findById(anyLong())).thenAnswer(invocation ->
                    Optional.ofNullable(mechanics.get(invocation.getArgument(0))));
            when(mechanicManager.findAll()).thenAnswer(invocation -> List.copyOf(mechanics.values()));

            when(repairOrderManager.save(any(RepairOrder.class))).thenAnswer(invocation ->
                    persistOrder(invocation.getArgument(0)));
            when(repairOrderManager.saveAndFlush(any(RepairOrder.class))).thenAnswer(invocation ->
                    persistOrder(invocation.getArgument(0)));
            when(repairOrderManager.findById(anyLong())).thenAnswer(invocation ->
                    Optional.ofNullable(orders.get(invocation.getArgument(0))));
            when(repairOrderManager.findAll()).thenAnswer(invocation -> List.copyOf(orders.values()));
            when(repairOrderManager.findByStatus(any())).thenAnswer(invocation -> orders.values().stream()
                    .filter(order -> order.getStatus() == invocation.getArgument(0))
                    .toList());
            when(repairOrderManager.findByCarVin(anyString())).thenAnswer(invocation -> orders.values().stream()
                    .filter(order -> order.getCar().getVin().equals(invocation.getArgument(0)))
                    .toList());
            when(repairOrderManager.existsByMechanicIdAndStatus(anyLong(), any()))
                    .thenAnswer(invocation -> orders.values().stream()
                            .anyMatch(order -> order.getStatus() == invocation.getArgument(1)
                                    && order.getMechanic() != null
                                    && order.getMechanic().getId().equals(invocation.getArgument(0))));
        }

        private RepairOrder persistOrder(RepairOrder order) {
            if (order.getId() == null) {
                TestFixtures.withId(order, nextOrderId++);
            }
            order.getJobs().stream()
                    .filter(job -> job.getId() == null)
                    .forEach(job -> TestFixtures.withId(job, nextJobId++));
            orders.put(order.getId(), order);
            return order;
        }

        private void registerClientAndCar(Client owner, Car registeredCar) {
            if (!carService.getClients().contains(owner)) {
                carService.registerClient(owner);
            }
            if (!carService.getCars().containsValue(registeredCar)) {
                carService.registerCar(registeredCar);
            }
        }

        private RepairOrder createOrder(OrderPriority priority) {
            return service.createOrder(car.getVin(), priority);
        }

        private RepairOrder orderAt(OrderStatus status) {
            RepairOrder order = createOrder(OrderPriority.NORMAL);
            switch (status) {
                case CREATED -> service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
                case DIAGNOSED -> {
                    service.diagnose(order.getId());
                    service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
                }
                case APPROVED -> {
                    service.diagnose(order.getId());
                    service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
                    service.approve(order.getId());
                }
                case IN_PROGRESS -> {
                    service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
                    service.diagnose(order.getId());
                    service.approve(order.getId());
                    service.assignMechanic(order.getId(), mechanic.getId());
                    service.startProgress(order.getId());
                }
                case COMPLETED -> {
                    service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
                    service.diagnose(order.getId());
                    service.approve(order.getId());
                    service.assignMechanic(order.getId(), mechanic.getId());
                    service.startProgress(order.getId());
                    RepairJob job = service.getOrder(order.getId()).getJobs().get(0);
                    service.completeJob(order.getId(), job.getId());
                    service.complete(order.getId());
                }
                case CANCELLED -> service.cancel(order.getId());
            }
            return service.getOrder(order.getId());
        }

        private void prepareForOperation(RepairOrder order, Operation operation) {
            if (order.getStatus() == OrderStatus.APPROVED && operation == Operation.START) {
                service.assignMechanic(order.getId(), mechanic.getId());
            }
            if (order.getStatus() == OrderStatus.IN_PROGRESS && operation == Operation.COMPLETE) {
                service.completeJob(order.getId(), order.getJobs().get(0).getId());
            }
        }

        private void invoke(RepairOrder order, Operation operation) {
            switch (operation) {
                case DIAGNOSE -> service.diagnose(order.getId());
                case APPROVE -> service.approve(order.getId());
                case START -> service.startProgress(order.getId());
                case COMPLETE -> service.complete(order.getId());
                case CANCEL -> service.cancel(order.getId());
            }
        }

        private RepairOrder orderReadyForProgress() {
            RepairOrder order = createOrder(OrderPriority.NORMAL);
            service.addJob(order.getId(), TestFixtures.job(BigDecimal.ZERO, BigDecimal.TEN));
            service.diagnose(order.getId());
            service.approve(order.getId());
            service.assignMechanic(order.getId(), mechanic.getId());
            return service.getOrder(order.getId());
        }

        private RepairOrder completedOrder() {
            RepairOrder order = orderReadyForProgress();
            RepairJob job = service.getOrder(order.getId()).getJobs().get(0);
            service.startProgress(order.getId());
            service.completeJob(order.getId(), job.getId());
            service.complete(order.getId());
            return service.getOrder(order.getId());
        }

        private void invokeModification(RepairOrder order, Modification modification, RepairJob job) {
            switch (modification) {
                case ADD_JOB -> service.addJob(order.getId(), job);
                case ASSIGN_MECHANIC -> service.assignMechanic(order.getId(), mechanic.getId());
                case COMPLETE_JOB -> service.completeJob(order.getId(), 999L);
                case CANCEL -> service.cancel(order.getId());
            }
        }
    }

}

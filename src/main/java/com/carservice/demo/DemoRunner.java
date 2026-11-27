package com.carservice.demo;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.service.CarService;
import com.carservice.service.ConcurrentOrderUpdateDemoService;
import com.carservice.service.RepairOrderService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@Profile("!test")
public class DemoRunner implements CommandLineRunner {
    private static final String DEMO_VIN = "WVWZZZ1JZXW000001";
    private static final String MECHANIC_NAME = "Ivan Petrenko";

    private final CarService carService;
    private final RepairOrderService orderService;
    private final ConcurrentOrderUpdateDemoService concurrentOrderUpdateDemo;

    public DemoRunner(
            CarService carService,
            RepairOrderService orderService,
            ConcurrentOrderUpdateDemoService concurrentOrderUpdateDemo
    ) {
        this.carService = carService;
        this.orderService = orderService;
        this.concurrentOrderUpdateDemo = concurrentOrderUpdateDemo;
    }

    @Override
    public void run(String... args) {
        Car car = carService.findCarByVin(DEMO_VIN)
                .orElseGet(this::registerDemoData);
        Mechanic mechanic = findOrRegisterMechanic();

        RepairOrder order = orderService.findByCarVin(DEMO_VIN).stream()
                .filter(candidate -> candidate.getPriority() == OrderPriority.URGENT)
                .findFirst()
                .orElseGet(() -> createDemoOrder(car));

        Long orderId = order.getId();
        order = orderService.getOrder(orderId);
        System.out.printf(
                "LOADED AFTER RESTART: order #%d, status=%s, jobs=%d%n",
                order.getId(),
                order.getStatus(),
                order.getJobs().size()
        );

        demonstrateInvalidBatch(order);
        continueLifecycle(order, mechanic);
        runConcurrentUpdateScenario();
        runUrgentSurchargeScenario();
        runCorporateDiscountScenario();
        runBusyMechanicScenario(mechanic);
        runForbiddenTransitionScenario();
        runCancellationScenario();
    }

    private Car registerDemoData() {
        Client client = carService.registerClient(new Client(
                "Alice Johnson",
                "+380501234567",
                "alice@example.com"
        ));
        Car car = carService.registerCar(new Car(
                DEMO_VIN,
                "Volkswagen",
                "Golf",
                2020,
                client
        ));
        carService.registerMechanic(new Mechanic(MECHANIC_NAME, "Engine diagnostics"));
        System.out.println("[OK] Registered demo client, car, and mechanic");
        return car;
    }

    private Mechanic findOrRegisterMechanic() {
        return carService.getMechanics().stream()
                .filter(mechanic -> mechanic.getName().equals(MECHANIC_NAME))
                .findFirst()
                .orElseGet(() -> carService.registerMechanic(
                        new Mechanic(MECHANIC_NAME, "Engine diagnostics")
                ));
    }

    private RepairOrder createDemoOrder(Car car) {
        RepairOrder order = orderService.createOrder(car.getVin(), OrderPriority.URGENT);
        order = orderService.addJobs(order.getId(), List.of(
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
        ));
        System.out.printf("CREATED: order #%d, status=%s%n", order.getId(), order.getStatus());
        return order;
    }

    private void demonstrateInvalidBatch(RepairOrder order) {
        int originalJobCount = order.getJobs().size();
        OrderStatus originalStatus = order.getStatus();
        try {
            orderService.addJobs(order.getId(), List.of(
                    new RepairOrderService.JobRequest(
                            "Valid job",
                            BigDecimal.ONE,
                            BigDecimal.ONE
                    ),
                    new RepairOrderService.JobRequest(
                            "Invalid job",
                            BigDecimal.ONE.negate(),
                            BigDecimal.ZERO
                    )
            ));
            System.out.println("[ERROR] Invalid batch was unexpectedly accepted");
        } catch (IllegalArgumentException expected) {
            RepairOrder reloaded = orderService.getOrder(order.getId());
            boolean unchanged = reloaded.getJobs().size() == originalJobCount
                    && reloaded.getStatus() == originalStatus;
            System.out.printf(
                    "[EXPECTED ERROR] Invalid batch rejected: %s; nothing saved=%s%n",
                    expected.getMessage(),
                    unchanged
            );
        }
    }

    private void continueLifecycle(RepairOrder initialOrder, Mechanic mechanic) {
        RepairOrder order = initialOrder;
        if (order.getStatus() == OrderStatus.COMPLETED) {
            printPrices(order);
            return;
        }

        if (order.getStatus() == OrderStatus.CREATED) {
            order = orderService.diagnose(order.getId());
        }
        if (order.getStatus() == OrderStatus.DIAGNOSED) {
            order = orderService.approve(order.getId());
        }
        if (order.getStatus() == OrderStatus.APPROVED) {
            order = orderService.assignMechanic(order.getId(), mechanic.getId());
            order = orderService.startProgress(order.getId());
        }
        if (order.getStatus() != OrderStatus.IN_PROGRESS) {
            throw new IllegalStateException("Cannot continue demo order in status " + order.getStatus());
        }

        demonstrateIncompleteCompletion(order);
        long orderId = order.getId();
        order.getJobs().stream()
                .filter(job -> !job.isCompleted())
                .map(job -> job.getId())
                .forEach(jobId -> orderService.completeJob(orderId, jobId));

        printPrices(order);
        RepairOrder completed = orderService.complete(order.getId());
        System.out.printf("COMPLETED: order #%d, status=%s%n", completed.getId(), completed.getStatus());
        System.out.println("[OK] Final commercial price: " + completed.getFinalPrice());
    }

    private void demonstrateIncompleteCompletion(RepairOrder order) {
        if (order.getJobs().stream().noneMatch(job -> !job.isCompleted())) {
            return;
        }
        try {
            orderService.complete(order.getId());
            System.out.println("[ERROR] Order with unfinished jobs was unexpectedly completed");
        } catch (IllegalStateException expected) {
            RepairOrder reloaded = orderService.getOrder(order.getId());
            boolean unchanged = reloaded.getStatus() == OrderStatus.IN_PROGRESS
                    && reloaded.getCompletedAt() == null
                    && reloaded.getFinalPrice() == null;
            System.out.printf(
                    "[EXPECTED ERROR] Unfinished jobs prevent completion: %s; nothing saved=%s%n",
                    expected.getMessage(),
                    unchanged
            );
        }
    }

    private void printPrices(RepairOrder order) {
        System.out.println("[OK] Base price: " + orderService.calculateBasePrice(order.getId()));
        System.out.println("[OK] Final commercial price: " + orderService.calculateFinalPrice(order.getId()));
    }

    private void runUrgentSurchargeScenario() {
        RepairOrder order = findOrCreateOrder(
                "DMO-URG-00000001",
                "Urgent Surcharge Client",
                "urgent-surcharge@example.com",
                OrderPriority.URGENT,
                standardJobs()
        );
        System.out.println("[SCENARIO] URGENT surcharge");
        System.out.println("[OK] Base price: " + orderService.calculateBasePrice(order.getId()));
        System.out.println("[OK] Price with URGENT surcharge: "
                + orderService.calculateFinalPrice(order.getId()));
    }

    private void runConcurrentUpdateScenario() {
        RepairOrder order = findOrCreateOrder(
                "DMO-LOCK-00000001",
                "Concurrent Update Client",
                "concurrent-update@example.com",
                OrderPriority.NORMAL,
                List.of()
        );
        if (order.getStatus() == OrderStatus.DIAGNOSED) {
            System.out.printf(
                    "[OK] Concurrent update conflict was already demonstrated: order #%d, status=%s%n",
                    order.getId(),
                    order.getStatus()
            );
            return;
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new IllegalStateException(
                    "Concurrent update demo order must be CREATED or DIAGNOSED, but was " + order.getStatus()
            );
        }

        System.out.println("[SCENARIO] Reject a concurrent update to the same order");
        try {
            concurrentOrderUpdateDemo.demonstrate(order.getId());
            System.out.println("[ERROR] Concurrent order update was unexpectedly accepted");
        } catch (ConcurrentOrderUpdateException expected) {
            System.out.println("[EXPECTED ERROR] " + expected.getMessage());
        }
    }

    private void runCorporateDiscountScenario() {
        String vin = "DMO-CORP-00000001";
        RepairOrder order = orderService.findByCarVin(vin).stream()
                .findFirst()
                .orElseGet(() -> {
                    Client client = carService.registerClient(new CorporateClient(
                            "Corporate Demo Contact",
                            "+380931112244",
                            "corporate-demo@example.com",
                            "Demo Fleet",
                            new ClientDiscount(new BigDecimal("15"), new BigDecimal("10"))
                    ));
                    Car car = carService.registerCar(new Car(
                            vin,
                            "Toyota",
                            "Corolla",
                            2021,
                            client
                    ));
                    RepairOrder created = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
                    return orderService.addJobs(created.getId(), standardJobs());
                });
        System.out.println("[SCENARIO] Corporate client discount");
        System.out.println("[OK] Base price: " + orderService.calculateBasePrice(order.getId()));
        System.out.println("[OK] Price after corporate discount: "
                + orderService.calculateFinalPrice(order.getId()));
    }

    private void runBusyMechanicScenario(Mechanic mechanic) {
        String activeVin = "DMO-BUSY-ACTIVE01";
        RepairOrder activeOrder = findOrCreateOrder(
                activeVin,
                "Busy Scenario Client",
                "busy-active@example.com",
                OrderPriority.NORMAL,
                List.of(new RepairOrderService.JobRequest(
                        "Suspension repair",
                        new BigDecimal("150.00"),
                        new BigDecimal("200.00")
                ))
        );
        activeOrder = advanceToInProgress(activeOrder, mechanic);

        RepairOrder conflictingOrder = findOrCreateOrder(
                "DMO-BUSY-OTHER001",
                "Conflicting Scenario Client",
                "busy-other@example.com",
                OrderPriority.NORMAL,
                List.of(new RepairOrderService.JobRequest(
                        "Brake inspection",
                        new BigDecimal("25.00"),
                        BigDecimal.ZERO
                ))
        );
        OrderStatus originalStatus = conflictingOrder.getStatus();

        System.out.println("[SCENARIO] Reject assignment of a busy mechanic");
        try {
            orderService.assignMechanic(conflictingOrder.getId(), mechanic.getId());
            System.out.println("[ERROR] Busy mechanic was unexpectedly assigned");
        } catch (IllegalStateException expected) {
            RepairOrder reloaded = orderService.getOrder(conflictingOrder.getId());
            boolean unchanged = reloaded.getStatus() == originalStatus
                    && reloaded.getMechanic() == null;
            System.out.printf(
                    "[EXPECTED ERROR] Busy mechanic assignment rejected: %s; nothing saved=%s%n",
                    expected.getMessage(),
                    unchanged
            );
        }
        System.out.printf(
                "[OK] Busy order remains active: #%d, status=%s%n",
                activeOrder.getId(),
                activeOrder.getStatus()
        );
    }

    private RepairOrder advanceToInProgress(RepairOrder order, Mechanic mechanic) {
        if (order.getStatus() == OrderStatus.CREATED) {
            order = orderService.diagnose(order.getId());
        }
        if (order.getStatus() == OrderStatus.DIAGNOSED) {
            order = orderService.approve(order.getId());
        }
        if (order.getStatus() == OrderStatus.APPROVED) {
            order = orderService.assignMechanic(order.getId(), mechanic.getId());
            order = orderService.startProgress(order.getId());
        }
        if (order.getStatus() != OrderStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Busy mechanic scenario order must remain IN_PROGRESS, but was " + order.getStatus()
            );
        }
        return order;
    }

    private void runForbiddenTransitionScenario() {
        RepairOrder order = findOrCreateOrder(
                "DMO-FORBID-000001",
                "Forbidden Transition Client",
                "forbidden-transition@example.com",
                OrderPriority.NORMAL,
                List.of()
        );
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new IllegalStateException("Forbidden transition scenario must remain CREATED");
        }

        System.out.println("[SCENARIO] Reject forbidden CREATED -> COMPLETED transition");
        try {
            orderService.complete(order.getId());
            System.out.println("[ERROR] CREATED -> COMPLETED transition unexpectedly succeeded");
        } catch (IllegalStateException expected) {
            RepairOrder reloaded = orderService.getOrder(order.getId());
            boolean unchanged = reloaded.getStatus() == OrderStatus.CREATED
                    && reloaded.getCompletedAt() == null
                    && reloaded.getFinalPrice() == null;
            System.out.printf(
                    "[EXPECTED ERROR] Forbidden transition rejected: %s; nothing saved=%s%n",
                    expected.getMessage(),
                    unchanged
            );
        }
    }

    private void runCancellationScenario() {
        RepairOrder order = findOrCreateOrder(
                "DMO-CANCEL-000001",
                "Cancellation Scenario Client",
                "cancellation@example.com",
                OrderPriority.NORMAL,
                List.of()
        );
        if (order.getStatus() == OrderStatus.CREATED
                || order.getStatus() == OrderStatus.DIAGNOSED
                || order.getStatus() == OrderStatus.APPROVED) {
            order = orderService.cancel(order.getId());
        }
        if (order.getStatus() != OrderStatus.CANCELLED) {
            throw new IllegalStateException(
                    "Cancellation scenario order must be CANCELLED, but was " + order.getStatus()
            );
        }
        System.out.printf("[SCENARIO] Order cancellation: #%d, status=%s%n",
                order.getId(), order.getStatus());
    }

    private RepairOrder findOrCreateOrder(
            String vin,
            String clientName,
            String clientEmail,
            OrderPriority priority,
            List<RepairOrderService.JobRequest> jobs
    ) {
        return orderService.findByCarVin(vin).stream()
                .findFirst()
                .orElseGet(() -> {
                    Car car = carService.findCarByVin(vin)
                            .orElseGet(() -> {
                                Client client = carService.registerClient(new Client(
                                        clientName,
                                        "+380501234599",
                                        clientEmail
                                ));
                                return carService.registerCar(new Car(
                                        vin,
                                        "Demo",
                                        "Scenario",
                                        2022,
                                        client
                                ));
                            });
                    RepairOrder created = orderService.createOrder(car.getVin(), priority);
                    return jobs.isEmpty()
                            ? created
                            : orderService.addJobs(created.getId(), jobs);
                });
    }

    private static List<RepairOrderService.JobRequest> standardJobs() {
        return List.of(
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
    }
}

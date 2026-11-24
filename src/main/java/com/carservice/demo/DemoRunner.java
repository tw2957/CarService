package com.carservice.demo;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.service.CarService;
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

    public DemoRunner(CarService carService, RepairOrderService orderService) {
        this.carService = carService;
        this.orderService = orderService;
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

        order = orderService.getOrder(order.getId());
        System.out.printf(
                "LOADED AFTER RESTART: order #%d, status=%s, jobs=%d%n",
                order.getId(),
                order.getStatus(),
                order.getJobs().size()
        );

        demonstrateInvalidBatch(order);
        continueLifecycle(order, mechanic);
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
}

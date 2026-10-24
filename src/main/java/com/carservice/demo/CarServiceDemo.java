package com.carservice.demo;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PriceCalculator;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRule;
import com.carservice.pricing.UrgentSurchargeRule;
import com.carservice.repository.memory.InMemoryRepairOrderRepository;
import com.carservice.service.CarService;
import com.carservice.service.RepairOrderService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class CarServiceDemo {

    public static void main(String[] args) {
        CarService carService = new CarService();
        PriceCalculator priceCalculator = new PriceCalculator(
                List.of(new UrgentSurchargeRule(), new ClientDiscountRule()),
                new BigDecimal("50.00")
        );
        RepairOrderService orderService = new RepairOrderService(
                new InMemoryRepairOrderRepository(),
                carService,
                priceCalculator
        );

        Client client = new Client(1L, "Alice Johnson", "+380501234567", "alice@example.com");
        Car car = new Car("WVWZZZ1JZXW000001", "Volkswagen", "Golf", 2020, client);
        Mechanic mechanic = new Mechanic(1L, "Ivan Petrenko", "Engine diagnostics");

        carService.registerClient(client);
        carService.registerCar(car);
        carService.registerMechanic(mechanic);
        System.out.println("[OK] Registered client, car, and mechanic");

        RepairOrder urgentOrder = orderService.createOrder(car.getVin(), OrderPriority.URGENT);
        RepairJob diagnostics = new RepairJob(
                "Engine diagnostics",
                new BigDecimal("35.00"),
                new BigDecimal("80.00")
        );
        RepairJob oilService = new RepairJob(
                "Oil and filter replacement",
                new BigDecimal("120.50"),
                new BigDecimal("45.00")
        );

        orderService.addJob(urgentOrder.getId(), diagnostics);
        orderService.addJob(urgentOrder.getId(), oilService);
        orderService.diagnose(urgentOrder.getId());
        orderService.approve(urgentOrder.getId());
        orderService.assignMechanic(urgentOrder.getId(), mechanic);
        orderService.startProgress(urgentOrder.getId());
        orderService.completeJob(urgentOrder.getId(), diagnostics);
        orderService.completeJob(urgentOrder.getId(), oilService);
        orderService.complete(urgentOrder.getId());

        System.out.println("[OK] Order #" + urgentOrder.getId()
                + " state: CREATED -> DIAGNOSED -> APPROVED -> IN_PROGRESS -> COMPLETED");
        printCostBreakdown(urgentOrder, diagnostics, oilService);

        RepairOrder emptyOrder = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
        orderService.diagnose(emptyOrder.getId());
        try {
            orderService.approve(emptyOrder.getId());
            System.out.println("[ERROR] Empty order was approved unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Approve order with no jobs: " + error.getMessage());
        }

        RepairOrder noMechanicOrder = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
        RepairJob noMechanicJob = new RepairJob(
                "Brake inspection",
                new BigDecimal("0.00"),
                new BigDecimal("25.00")
        );
        orderService.addJob(noMechanicOrder.getId(), noMechanicJob);
        orderService.diagnose(noMechanicOrder.getId());
        orderService.approve(noMechanicOrder.getId());
        try {
            orderService.startProgress(noMechanicOrder.getId());
            System.out.println("[ERROR] Order started without a mechanic unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Start without mechanic: " + error.getMessage());
        }

        Client secondClient = new Client(2L, "Bob Smith", "+380671234567", "bob@example.com");
        Car secondCar = new Car("JH4TB2H26CC000002", "Honda", "S2000", 2012, secondClient);
        carService.registerClient(secondClient);
        carService.registerCar(secondCar);

        RepairOrder busyOrder = orderService.createOrder(secondCar.getVin(), OrderPriority.NORMAL);
        RepairJob busyOrderJob = new RepairJob(
                "Suspension repair",
                new BigDecimal("200.00"),
                new BigDecimal("150.00")
        );
        orderService.addJob(busyOrder.getId(), busyOrderJob);
        orderService.diagnose(busyOrder.getId());
        orderService.approve(busyOrder.getId());
        orderService.assignMechanic(busyOrder.getId(), mechanic);
        orderService.startProgress(busyOrder.getId());

        RepairOrder mechanicConflictOrder = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
        try {
            orderService.assignMechanic(mechanicConflictOrder.getId(), mechanic);
            System.out.println("[ERROR] Busy mechanic was assigned unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Assign busy mechanic: " + error.getMessage());
        }
        orderService.completeJob(busyOrder.getId(), busyOrderJob);
        orderService.complete(busyOrder.getId());

        RepairOrder cancelledOrder = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
        orderService.cancel(cancelledOrder.getId());
        try {
            orderService.addJob(cancelledOrder.getId(), new RepairJob(
                    "Post-cancellation inspection",
                    new BigDecimal("10.00"),
                    new BigDecimal("10.00")
            ));
            System.out.println("[ERROR] Cancelled order was modified unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Modify cancelled order: " + error.getMessage());
        }

        try {
            orderService.addJob(urgentOrder.getId(), new RepairJob(
                    "Post-completion inspection",
                    new BigDecimal("10.00"),
                    new BigDecimal("10.00")
            ));
            System.out.println("[ERROR] Completed order was modified unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Modify completed order: " + error.getMessage());
        }

        RepairOrder illegalTransitionOrder = orderService.createOrder(car.getVin(), OrderPriority.NORMAL);
        try {
            orderService.complete(illegalTransitionOrder.getId());
            System.out.println("[ERROR] Illegal CREATED -> COMPLETED transition succeeded unexpectedly");
        } catch (IllegalStateException error) {
            System.out.println("[EXPECTED ERROR] Illegal status transition: " + error.getMessage());
        }

        try {
            carService.registerCar(new Car(
                    car.getVin(),
                    "Volkswagen",
                    "Golf",
                    2020,
                    client
            ));
            System.out.println("[ERROR] Duplicate VIN was registered unexpectedly");
        } catch (IllegalArgumentException error) {
            System.out.println("[EXPECTED ERROR] Duplicate VIN: " + error.getMessage());
        }

        System.out.println();
        System.out.println("=== CORPORATE CLIENT DISCOUNTS ===");
        ClientDiscount acmeDiscount = new ClientDiscount(
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        CorporateClient acme = new CorporateClient(
                3L,
                "Acme Representative",
                "+380931112233",
                "fleet@acme.example",
                "Acme Logistics",
                acmeDiscount
        );
        Car acmeCar = new Car("ACMZZZ1JZXW000003", "Toyota", "Corolla", 2021, acme);
        carService.registerClient(acme);
        carService.registerCar(acmeCar);

        RepairOrder acmeUrgentOrder = orderService.createOrder(acmeCar.getVin(), OrderPriority.URGENT);
        orderService.addJob(acmeUrgentOrder.getId(), new RepairJob(
                "Engine diagnostics",
                new BigDecimal("35.00"),
                new BigDecimal("80.00")
        ));
        orderService.addJob(acmeUrgentOrder.getId(), new RepairJob(
                "Oil and filter replacement",
                new BigDecimal("120.50"),
                new BigDecimal("45.00")
        ));

        RepairOrder acmeNormalOrder = orderService.createOrder(acmeCar.getVin(), OrderPriority.NORMAL);
        orderService.addJob(acmeNormalOrder.getId(), new RepairJob(
                "Engine diagnostics",
                new BigDecimal("35.00"),
                new BigDecimal("80.00")
        ));
        orderService.addJob(acmeNormalOrder.getId(), new RepairJob(
                "Oil and filter replacement",
                new BigDecimal("120.50"),
                new BigDecimal("45.00")
        ));

        System.out.println("[OK] Acme Logistics URGENT total without discount: "
                + commercialPrice(acmeUrgentOrder, OrderPriority.URGENT, ClientDiscount.NONE));
        System.out.println("[OK] Acme Logistics URGENT total with discount: "
                + orderService.calculateFinalPrice(acmeUrgentOrder.getId()));
        System.out.println("[OK] Acme Logistics NORMAL total without discount: "
                + commercialPrice(acmeNormalOrder, OrderPriority.NORMAL, ClientDiscount.NONE));
        System.out.println("[OK] Acme Logistics NORMAL total with discount: "
                + orderService.calculateFinalPrice(acmeNormalOrder.getId()));

        try {
            new ClientDiscount(new BigDecimal("120"), BigDecimal.ZERO);
            System.out.println("[ERROR] 120% labor discount was accepted unexpectedly");
        } catch (IllegalArgumentException error) {
            System.out.println("[EXPECTED ERROR] Invalid discount: " + error.getMessage());
        }
        try {
            new ClientDiscount(BigDecimal.ZERO, new BigDecimal("-5"));
            System.out.println("[ERROR] -5% parts discount was accepted unexpectedly");
        } catch (IllegalArgumentException error) {
            System.out.println("[EXPECTED ERROR] Invalid discount: " + error.getMessage());
        }
        try {
            new CorporateClient(
                    4L,
                    "Invalid Company Contact",
                    "+380941234567",
                    "invalid@example.com",
                    "   ",
                    ClientDiscount.NONE
            );
            System.out.println("[ERROR] Blank company name was accepted unexpectedly");
        } catch (IllegalArgumentException error) {
            System.out.println("[EXPECTED ERROR] Invalid company name: " + error.getMessage());
        }
    }

    private static void printCostBreakdown(
            RepairOrder order,
            RepairJob diagnostics,
            RepairJob oilService
    ) {
        System.out.println("[COST CALCULATION BREAKDOWN]");
        printPriorityBreakdown(order, OrderPriority.NORMAL, diagnostics, oilService);
        System.out.println();
        printPriorityBreakdown(order, OrderPriority.URGENT, diagnostics, oilService);
    }

    private static void printPriorityBreakdown(
            RepairOrder order,
            OrderPriority priority,
            RepairJob diagnostics,
            RepairJob oilService
    ) {
        System.out.println("-- Under " + priority + " priority"
                + (priority == OrderPriority.URGENT ? " (+20% on labor)" : "") + ":");
        printJobCost(diagnostics, priority, "Diagnostics");
        printJobCost(oilService, priority, "Oil service");
        System.out.println("   Total (" + priority + "): "
                + commercialPrice(order, priority, ClientDiscount.NONE));
    }

    private static void printJobCost(RepairJob job, OrderPriority priority, String label) {
        String laborLabel = priority == OrderPriority.URGENT ? "urgent labor" : "labor";
        BigDecimal subtotal = commercialPrice(
                new PriceBreakdown(job.getPartsCost(), job.getLaborCost()),
                priority,
                ClientDiscount.NONE
        );
        BigDecimal labor = priority == OrderPriority.URGENT
                ? job.getLaborCost().multiply(new BigDecimal("1.20")).setScale(2, RoundingMode.HALF_UP)
                : job.getLaborCost();
        System.out.println("   " + label
                + ": parts=" + job.getPartsCost()
                + ", " + laborLabel + "=" + labor
                + " (subtotal: " + subtotal + ")");
    }

    private static BigDecimal commercialPrice(
            RepairOrder order,
            OrderPriority priority,
            ClientDiscount discount
    ) {
        return commercialPrice(
                new PriceBreakdown(order.calculatePartsSubtotal(), order.calculateLaborSubtotal()),
                priority,
                discount
        );
    }

    private static BigDecimal commercialPrice(
            PriceBreakdown base,
            OrderPriority priority,
            ClientDiscount discount
    ) {
        PricingContext context = new PricingContext(
                priority == OrderPriority.URGENT,
                discount.getLaborPercent(),
                discount.getPartsPercent()
        );
        List<PricingRule> rules = List.of(new UrgentSurchargeRule(), new ClientDiscountRule());
        return new PriceCalculator(rules, new BigDecimal("0.00"))
                .calculate(base, context);
    }
}

package com.carservice.demo;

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
import com.carservice.pricing.PricingRule;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.pricing.UrgentSurchargeRule;
import com.carservice.repository.memory.InMemoryRepairOrderRepository;
import com.carservice.repository.memory.InMemoryClientRepository;
import com.carservice.repository.memory.InMemoryCarRepository;
import com.carservice.repository.memory.InMemoryMechanicRepository;
import com.carservice.service.CarService;
import com.carservice.service.OrderNotFoundException;
import com.carservice.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;
import java.time.Clock;

public final class CarServiceDemo {

    private CarServiceDemo() {
    }

    public static void main(String[] args) {
        DemoContext context = createContext();
        registerInitialObjects(context);
        runFullLifecycle(context);
        runEmptyApprovalScenario(context);
        runStartWithoutMechanicScenario(context);
        runBusyMechanicScenario(context);
        runCompletedOrderModificationScenario(context);
        runCancelledOrderScenarios(context);
        runForbiddenTransitionScenario(context);
        runInvalidInputScenarios(context);
        runPricingAndRetrievalScenario(context);
        runMinimumPriceScenario(context);
        runMissingOrderScenario(context);
        runSearchScenario(context);
        runPricingRuleOrderScenario(context);
    }

    private static DemoContext createContext() {
        InMemoryClientRepository clientRepository = new InMemoryClientRepository();
        InMemoryCarRepository carRepository = new InMemoryCarRepository();
        InMemoryMechanicRepository mechanicRepository = new InMemoryMechanicRepository();
        CarService carService = new CarService(clientRepository, carRepository, mechanicRepository);
        PricingRuleEngine priceCalculator = new PricingRuleEngine(
                List.of(new UrgentSurchargeRule(), new ClientDiscountRule()),
                new BigDecimal("50.00")
        );
        RepairOrderService orderService = new RepairOrderService(
                new InMemoryRepairOrderRepository(),
                carService,
                priceCalculator,
                mechanicRepository,
                Clock.systemUTC()
        );
        return new DemoContext(carService, orderService);
    }

    private static void registerInitialObjects(DemoContext context) {
        printHeader("Register clients, cars, and mechanics");

        Client client = new Client(1L, "Alice Johnson", "+380501234567", "alice@example.com");
        Car car = new Car("WVWZZZ1JZXW000001", "Volkswagen", "Golf", 2020, client);
        Mechanic mechanic = new Mechanic(1L, "Ivan Petrenko", "Engine diagnostics");
        Mechanic secondMechanic = new Mechanic(2L, "Olena Kovalenko", "Brakes");

        context.carService().registerClient(client);
        context.carService().registerCar(car);
        context.carService().registerMechanic(mechanic);
        context.carService().registerMechanic(secondMechanic);

        Client secondClient = new Client(2L, "Bob Smith", "+380671234567", "bob@example.com");
        Car secondCar = new Car("JH4TB2H26CC000002", "Honda", "S2000", 2012, secondClient);
        context.carService().registerClient(secondClient);
        context.carService().registerCar(secondCar);

        context.setClient(client);
        context.setCar(car);
        context.setMechanic(mechanic);
        context.setSecondCar(secondCar);
        System.out.println("[OK] Registered clients, cars, and mechanics");
    }

    private static void runFullLifecycle(DemoContext context) {
        printHeader("Full URGENT order lifecycle");

        RepairOrder order = context.orderService().createOrder(
                context.car().getVin(),
                OrderPriority.URGENT
        );
        context.setPrimaryOrder(order);
        printStatus("create order", order);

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
        context.setDiagnostics(diagnostics);
        context.setOilService(oilService);

        addJob(context.orderService(), order, diagnostics);
        addJob(context.orderService(), order, oilService);
        diagnose(context.orderService(), order);
        approve(context.orderService(), order);
        assignMechanic(context.orderService(), order, context.mechanic());
        startProgress(context.orderService(), order);
        completeJob(context.orderService(), order, diagnostics);
        completeJob(context.orderService(), order, oilService);
        complete(context.orderService(), order);

        System.out.println("[OK] Base price: " + context.orderService().calculateBasePrice(order.getId()));
        System.out.println("[OK] Commercial price: " + context.orderService().calculateFinalPrice(order.getId()));
    }

    private static void runEmptyApprovalScenario(DemoContext context) {
        printHeader("Reject approval of an empty order");

        RepairOrder order = createOrder(context, OrderPriority.NORMAL);
        diagnose(context.orderService(), order);
        try {
            context.orderService().approve(order.getId());
            System.out.println("[ERROR] Empty order was approved unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, order, error);
        }
    }

    private static void runStartWithoutMechanicScenario(DemoContext context) {
        printHeader("Reject start without a mechanic");

        RepairOrder order = createOrder(context, OrderPriority.NORMAL);
        addJob(context.orderService(), order, new RepairJob(
                "Brake inspection",
                new BigDecimal("0.00"),
                new BigDecimal("25.00")
        ));
        diagnose(context.orderService(), order);
        approve(context.orderService(), order);
        try {
            context.orderService().startProgress(order.getId());
            System.out.println("[ERROR] Order started without a mechanic unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, order, error);
        }
    }

    private static void runBusyMechanicScenario(DemoContext context) {
        printHeader("Reject assignment of a busy mechanic");

        RepairOrder activeOrder = createOrder(context, OrderPriority.NORMAL, context.secondCar().getVin());
        RepairJob job = new RepairJob("Suspension repair", new BigDecimal("200.00"), new BigDecimal("150.00"));
        addJob(context.orderService(), activeOrder, job);
        diagnose(context.orderService(), activeOrder);
        approve(context.orderService(), activeOrder);
        assignMechanic(context.orderService(), activeOrder, context.mechanic());
        startProgress(context.orderService(), activeOrder);

        RepairOrder conflictingOrder = createOrder(context, OrderPriority.NORMAL);
        try {
            context.orderService().assignMechanic(conflictingOrder.getId(), context.mechanic().getId());
            System.out.println("[ERROR] Busy mechanic was assigned unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, conflictingOrder, error);
        }

        completeJob(context.orderService(), activeOrder, job);
        complete(context.orderService(), activeOrder);
    }

    private static void runCompletedOrderModificationScenario(DemoContext context) {
        printHeader("Reject modification of a completed order");

        try {
            context.orderService().addJob(context.primaryOrder().getId(), new RepairJob(
                    "Post-completion inspection",
                    new BigDecimal("10.00"),
                    new BigDecimal("10.00")
            ));
            System.out.println("[ERROR] Completed order was modified unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, context.primaryOrder(), error);
        }
    }

    private static void runCancelledOrderScenarios(DemoContext context) {
        printHeader("Reject modification and completion of a cancelled order");

        RepairOrder order = createOrder(context, OrderPriority.NORMAL);
        cancel(context.orderService(), order);

        try {
            context.orderService().addJob(order.getId(), new RepairJob(
                    "Post-cancellation inspection",
                    new BigDecimal("10.00"),
                    new BigDecimal("10.00")
            ));
            System.out.println("[ERROR] Cancelled order was modified unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, order, error);
        }

        try {
            context.orderService().completeJob(order.getId(), 999L);
            System.out.println("[ERROR] Cancelled order job was completed unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, order, error);
        }
    }

    private static void runForbiddenTransitionScenario(DemoContext context) {
        printHeader("Reject forbidden status transition");

        RepairOrder order = createOrder(context, OrderPriority.NORMAL);
        try {
            context.orderService().complete(order.getId());
            System.out.println("[ERROR] CREATED -> COMPLETED transition succeeded unexpectedly");
        } catch (RuntimeException error) {
            printExpectedErrorAndStatus(context, order, error);
        }
    }

    private static void runInvalidInputScenarios(DemoContext context) {
        printHeader("Reject invalid domain inputs");

        try {
            new RepairJob("Invalid negative cost", new BigDecimal("-1.00"), BigDecimal.ZERO);
            System.out.println("[ERROR] Negative cost was accepted unexpectedly");
        } catch (RuntimeException error) {
            System.out.println("[EXPECTED ERROR] Negative RepairJob cost: " + error.getMessage());
        }

        try {
            new Car(
                    " ",
                    "Volkswagen",
                    "Golf",
                    2020,
                    context.client()
            );
            System.out.println("[ERROR] Blank VIN was accepted unexpectedly");
        } catch (RuntimeException error) {
            System.out.println("[EXPECTED ERROR] Blank VIN: " + error.getMessage());
        }

        try {
            context.carService().registerCar(new Car(
                    context.car().getVin(),
                    "Volkswagen",
                    "Golf",
                    2020,
                    context.client()
            ));
            System.out.println("[ERROR] Duplicate VIN was accepted unexpectedly");
        } catch (RuntimeException error) {
            System.out.println("[EXPECTED ERROR] Duplicate VIN: " + error.getMessage());
        }
    }

    private static void runPricingAndRetrievalScenario(DemoContext context) {
        printHeader("Fetch order and calculate base/commercial prices");

        RepairOrder fetched = context.orderService().getOrder(context.primaryOrder().getId());
        System.out.println("[OK] Fetched order: #" + fetched.getId() + ", status=" + fetched.getStatus());
        System.out.println("[OK] Regular URGENT base price: "
                + context.orderService().calculateBasePrice(fetched.getId()));
        System.out.println("[OK] Regular URGENT commercial price: "
                + context.orderService().calculateFinalPrice(fetched.getId()));

        ClientDiscount discount = new ClientDiscount(new BigDecimal("15"), new BigDecimal("10"));
        CorporateClient corporateClient = new CorporateClient(
                3L,
                "Acme Representative",
                "+380931112233",
                "fleet@acme.example",
                "Acme Logistics",
                discount
        );
        Car corporateCar = new Car(
                "ACMZZZ1JZXW000003",
                "Toyota",
                "Corolla",
                2021,
                corporateClient
        );
        context.carService().registerClient(corporateClient);
        context.carService().registerCar(corporateCar);

        RepairOrder corporateUrgent = createPricedOrder(context, corporateCar, OrderPriority.URGENT);
        RepairOrder corporateNormal = createPricedOrder(context, corporateCar, OrderPriority.NORMAL);
        System.out.println("[OK] Acme Logistics URGENT commercial price: "
                + context.orderService().calculateFinalPrice(corporateUrgent.getId()));
        System.out.println("[OK] Acme Logistics NORMAL commercial price: "
                + context.orderService().calculateFinalPrice(corporateNormal.getId()));
    }

    private static void runMinimumPriceScenario(DemoContext context) {
        printHeader("Apply minimum commercial price");

        RepairOrder order = createOrder(context, OrderPriority.NORMAL);
        addJob(context.orderService(), order, new RepairJob(
                "Very cheap inspection",
                new BigDecimal("0.00"),
                new BigDecimal("10.00")
        ));
        System.out.println("[OK] Cheap order base price: "
                + context.orderService().calculateBasePrice(order.getId()));
        System.out.println("[OK] Cheap order final price: "
                + context.orderService().calculateFinalPrice(order.getId()));
    }

    private static void runMissingOrderScenario(DemoContext context) {
        printHeader("Reject lookup of a missing order");

        try {
            context.orderService().getOrder(9999);
            System.out.println("[ERROR] Missing order was returned unexpectedly");
        } catch (OrderNotFoundException error) {
            System.out.println("[EXPECTED ERROR] " + error.getMessage());
        }
    }

    private static void runSearchScenario(DemoContext context) {
        printHeader("Search completed orders");

        List<RepairOrder> completed = context.orderService().findByStatus(OrderStatus.COMPLETED);
        System.out.println("[OK] Completed orders: " + completed.stream()
                .map(order -> "#" + order.getId())
                .toList());
    }

    private static void runPricingRuleOrderScenario(DemoContext context) {
        printHeader("Show pricing rule order matters");

        PriceBreakdown base = new PriceBreakdown(
                context.primaryOrder().calculatePartsSubtotal(),
                context.primaryOrder().calculateLaborSubtotal()
        );
        PricingContext pricingContext = new PricingContext(
                false,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingRule fixedDiagnosticsFee = (current, ignored) ->
                current.withLabor(current.labor().add(new BigDecimal("15.00")));

        PricingRuleEngine feeThenDiscount = new PricingRuleEngine(
                List.of(fixedDiagnosticsFee, new ClientDiscountRule()),
                BigDecimal.ZERO
        );
        PricingRuleEngine discountThenFee = new PricingRuleEngine(
                List.of(new ClientDiscountRule(), fixedDiagnosticsFee),
                BigDecimal.ZERO
        );

        System.out.println("[OK] Fixed diagnostics fee then discount: "
                + feeThenDiscount.calculate(base, pricingContext));
        System.out.println("[OK] Discount then fixed diagnostics fee: "
                + discountThenFee.calculate(base, pricingContext));
    }

    private static RepairOrder createOrder(DemoContext context, OrderPriority priority) {
        return createOrder(context, priority, context.car().getVin());
    }

    private static RepairOrder createOrder(DemoContext context, OrderPriority priority, String vin) {
        RepairOrder order = context.orderService().createOrder(vin, priority);
        printStatus("create order", order);
        return order;
    }

    private static RepairOrder createPricedOrder(
            DemoContext context,
            Car car,
            OrderPriority priority
    ) {
        RepairOrder order = createOrder(context, priority, car.getVin());
        addJob(context.orderService(), order, new RepairJob(
                "Engine diagnostics",
                new BigDecimal("35.00"),
                new BigDecimal("80.00")
        ));
        addJob(context.orderService(), order, new RepairJob(
                "Oil and filter replacement",
                new BigDecimal("120.50"),
                new BigDecimal("45.00")
        ));
        return order;
    }

    private static void addJob(RepairOrderService service, RepairOrder order, RepairJob job) {
        printStatus("add job", service.addJob(order.getId(), job));
    }

    private static void diagnose(RepairOrderService service, RepairOrder order) {
        printStatus("diagnose", service.diagnose(order.getId()));
    }

    private static void approve(RepairOrderService service, RepairOrder order) {
        printStatus("approve", service.approve(order.getId()));
    }

    private static void assignMechanic(
            RepairOrderService service,
            RepairOrder order,
            Mechanic mechanic
    ) {
        printStatus("assign mechanic", service.assignMechanic(order.getId(), mechanic.getId()));
    }

    private static void startProgress(RepairOrderService service, RepairOrder order) {
        printStatus("start progress", service.startProgress(order.getId()));
    }

    private static void completeJob(
            RepairOrderService service,
            RepairOrder order,
            RepairJob job
    ) {
        printStatus("complete job", service.completeJob(order.getId(), job.getId()));
    }

    private static void complete(RepairOrderService service, RepairOrder order) {
        printStatus("complete order", service.complete(order.getId()));
    }

    private static void cancel(RepairOrderService service, RepairOrder order) {
        printStatus("cancel order", service.cancel(order.getId()));
    }

    private static void printStatus(String operation, RepairOrder order) {
        System.out.println("[STATUS] " + operation + " -> " + order.getStatus());
    }

    private static void printExpectedErrorAndStatus(
            DemoContext context,
            RepairOrder order,
            RuntimeException error
    ) {
        System.out.println("[EXPECTED ERROR] " + error.getMessage());
        printStatus("after rejected operation", context.orderService().getOrder(order.getId()));
    }

    private static void printHeader(String title) {
        System.out.println();
        System.out.println("=== " + title + " ===");
    }

    private static final class DemoContext {
        private final CarService carService;
        private final RepairOrderService orderService;
        private Client client;
        private Car car;
        private Car secondCar;
        private Mechanic mechanic;
        private RepairOrder primaryOrder;
        private RepairJob diagnostics;
        private RepairJob oilService;

        private DemoContext(CarService carService, RepairOrderService orderService) {
            this.carService = carService;
            this.orderService = orderService;
        }

        private CarService carService() {
            return carService;
        }

        private RepairOrderService orderService() {
            return orderService;
        }

        private Client client() {
            return client;
        }

        private void setClient(Client client) {
            this.client = client;
        }

        private Car car() {
            return car;
        }

        private void setCar(Car car) {
            this.car = car;
        }

        private Car secondCar() {
            return secondCar;
        }

        private void setSecondCar(Car secondCar) {
            this.secondCar = secondCar;
        }

        private Mechanic mechanic() {
            return mechanic;
        }

        private void setMechanic(Mechanic mechanic) {
            this.mechanic = mechanic;
        }

        private RepairOrder primaryOrder() {
            return primaryOrder;
        }

        private void setPrimaryOrder(RepairOrder primaryOrder) {
            this.primaryOrder = primaryOrder;
        }

        private void setDiagnostics(RepairJob diagnostics) {
            this.diagnostics = diagnostics;
        }

        private void setOilService(RepairJob oilService) {
            this.oilService = oilService;
        }
    }
}

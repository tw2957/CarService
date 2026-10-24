package com.carservice.service;

import com.carservice.domain.Car;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.repository.RepairOrderRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class RepairOrderService {
    private final RepairOrderRepository repository;
    private final CarService carService;
    private final PricingRuleEngine priceCalculator;

    public RepairOrderService(
            RepairOrderRepository repository,
            CarService carService,
            PricingRuleEngine priceCalculator
    ) {
        this.repository = requireNonNull(repository, "Repair order repository");
        this.carService = requireNonNull(carService, "Car service");
        this.priceCalculator = requireNonNull(priceCalculator, "Price calculator");
    }

    public RepairOrder createOrder(String vin, OrderPriority priority) {
        Optional<Car> registeredCar = carService.findCarByVin(vin);
        if (registeredCar.isEmpty()) {
            throw new IllegalArgumentException("No registered car found for VIN '" + vin + "'");
        }
        RepairOrder order = new RepairOrder(repository.nextId(), registeredCar.get(), priority);
        return repository.save(order);
    }

    public RepairOrder getOrder(long id) {
        return repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        return repository.findByStatus(status);
    }

    public List<RepairOrder> findByCarVin(String vin) {
        return repository.findByCarVin(vin);
    }

    public RepairOrder addJob(long orderId, RepairJob job) {
        return update(orderId, order -> order.addJob(job));
    }

    public RepairOrder diagnose(long orderId) {
        return update(orderId, RepairOrder::diagnose);
    }

    public RepairOrder approve(long orderId) {
        return update(orderId, RepairOrder::approve);
    }

    public RepairOrder assignMechanic(long orderId, Mechanic mechanic) {
        return update(orderId, order -> order.assignMechanic(mechanic));
    }

    public RepairOrder startProgress(long orderId) {
        return update(orderId, RepairOrder::startProgress);
    }

    public RepairOrder completeJob(long orderId, RepairJob job) {
        return update(orderId, order -> order.completeJob(job));
    }

    public RepairOrder complete(long orderId) {
        return update(orderId, RepairOrder::complete);
    }

    public RepairOrder cancel(long orderId) {
        return update(orderId, RepairOrder::cancel);
    }

    public BigDecimal calculateBasePrice(long orderId) {
        return getOrder(orderId).calculateBaseTotal();
    }

    public BigDecimal calculateFinalPrice(long orderId) {
        RepairOrder order = getOrder(orderId);
        PricingInput input = mapPricingInput(order);
        return priceCalculator.calculate(input.base(), input.context());
    }

    private RepairOrder update(long orderId, Consumer<RepairOrder> operation) {
        RepairOrder order = getOrder(orderId);
        operation.accept(order);
        return repository.save(order);
    }

    private PricingInput mapPricingInput(RepairOrder order) {
        ClientDiscount discount = order.getCar().getOwner().getDiscount();
        PriceBreakdown base = new PriceBreakdown(
                order.calculatePartsSubtotal(),
                order.calculateLaborSubtotal()
        );
        PricingContext context = new PricingContext(
                order.getPriority() == OrderPriority.URGENT,
                discount.getLaborPercent(),
                discount.getPartsPercent()
        );
        return new PricingInput(base, context);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        return Objects.requireNonNull(value, fieldName + " must not be null");
    }

    private record PricingInput(PriceBreakdown base, PricingContext context) {
    }
}

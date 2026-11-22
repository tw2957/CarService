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
import com.carservice.repository.MechanicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Service
public class RepairOrderService {
    private final RepairOrderRepository repository;
    private final CarService carService;
    private final PricingRuleEngine priceCalculator;
    private final MechanicRepository mechanicRepository;
    private final Clock clock;

    public RepairOrderService(
            RepairOrderRepository repository,
            CarService carService,
            PricingRuleEngine priceCalculator,
            MechanicRepository mechanicRepository,
            Clock clock
    ) {
        this.repository = requireNonNull(repository, "Repair order repository");
        this.carService = requireNonNull(carService, "Car service");
        this.priceCalculator = requireNonNull(priceCalculator, "Price calculator");
        this.mechanicRepository = requireNonNull(mechanicRepository, "Mechanic repository");
        this.clock = requireNonNull(clock, "Clock");
    }

    public RepairOrder createOrder(String vin, OrderPriority priority) {
        RepairOrder.requirePriority(priority);
        Optional<Car> registeredCar = carService.findCarByVin(vin);
        if (registeredCar.isEmpty()) {
            throw new IllegalArgumentException("No registered car found for VIN '" + vin + "'");
        }
        RepairOrder order = new RepairOrder(registeredCar.get(), priority);
        return repository.save(order);
    }

    public RepairOrder getOrder(long id) {
        return repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        return repository.findByStatus(status);
    }

    public List<RepairOrder> findByCarVin(String vin) {
        String normalizedVin = normalizeVin(vin);
        if (normalizedVin.isEmpty()) {
            return List.of();
        }
        return repository.findAll().stream()
                .filter(order -> order.getCar().getVin().equals(normalizedVin))
                .toList();
    }

    public RepairOrder addJob(long orderId, RepairJob job) {
        RepairOrder order = getOrder(orderId);
        order.addJob(job);
        return repository.save(order);
    }

    public RepairOrder diagnose(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.diagnose();
        return repository.save(order);
    }

    public RepairOrder approve(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.approve();
        return repository.save(order);
    }

    public RepairOrder assignMechanic(long orderId, long mechanicId) {
        RepairOrder order = getOrder(orderId);
        Mechanic mechanic = mechanicRepository.findById(mechanicId)
                .orElseThrow(() -> new MechanicNotFoundException(mechanicId));
        order.assignMechanic(mechanic);
        return repository.save(order);
    }

    public RepairOrder startProgress(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.startProgress();
        return repository.save(order);
    }

    public RepairOrder completeJob(long orderId, long jobId) {
        RepairOrder order = getOrder(orderId);
        if (order.getStatus() != OrderStatus.IN_PROGRESS) {
            order.completeJob(jobId);
            return repository.save(order);
        }
        if (order.getJobs().stream().noneMatch(job -> job.getId() != null && job.getId() == jobId)) {
            throw new RepairJobNotFoundException(jobId);
        }
        order.completeJob(jobId);
        return repository.save(order);
    }

    @Transactional
    public RepairOrder complete(long orderId) {
        RepairOrder order = getOrder(orderId);
        BigDecimal finalPrice = calculateFinalPrice(orderId);
        order.complete(finalPrice, clock.instant());
        return repository.save(order);
    }

    public RepairOrder cancel(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.cancel();
        return repository.save(order);
    }

    public BigDecimal calculateBasePrice(long orderId) {
        return getOrder(orderId).calculateBaseTotal();
    }

    public BigDecimal calculateFinalPrice(long orderId) {
        RepairOrder order = getOrder(orderId);
        PricingInput input = mapPricingInput(order);
        return priceCalculator.calculate(input.base(), input.context());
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

    private static String normalizeVin(String vin) {
        return vin == null ? "" : vin.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        return value;
    }

    private record PricingInput(PriceBreakdown base, PricingContext context) {
    }
}

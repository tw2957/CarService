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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RepairOrderService {
    public record JobRequest(
            String description,
            BigDecimal laborCost,
            BigDecimal partsCost
    ) {
    }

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

    /**
     * Creates an order in a write transaction.
     */
    @Transactional
    public RepairOrder createOrder(String vin, OrderPriority priority) {
        RepairOrder.requirePriority(priority);
        Optional<Car> registeredCar = carService.findCarByVin(vin);
        if (registeredCar.isEmpty()) {
            throw new IllegalArgumentException("No registered car found for VIN '" + vin + "'");
        }
        RepairOrder order = new RepairOrder(registeredCar.get(), priority);
        return save(order);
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
        return repository.findByCarVin(normalizedVin);
    }

    @Transactional
    public RepairOrder addJob(long orderId, RepairJob job) {
        RepairOrder order = getOrder(orderId);
        order.addJob(job);
        return save(order);
    }

    /**
     * Adds a batch of jobs atomically.
     *
     * <p>Every request is converted into a domain RepairJob before any job is added
     * to the order. The jobs are then added through the domain model and the order
     * is saved once. Any unchecked validation or domain exception rolls back the
     * transaction, leaving no job from the batch persisted.</p>
     */
    @Transactional
    public RepairOrder addJobs(long orderId, List<JobRequest> requests) {
        if (requests == null) {
            throw new IllegalArgumentException("Job requests must not be null");
        }

        RepairOrder order = getOrder(orderId);
        List<RepairJob> jobs = requests.stream()
                .map(request -> {
                    if (request == null) {
                        throw new IllegalArgumentException("Job request must not be null");
                    }
                    return new RepairJob(
                            request.description(),
                            request.partsCost(),
                            request.laborCost()
                    );
                })
                .toList();

        jobs.stream().forEach(order::addJob);
        return save(order);
    }

    @Transactional
    public RepairOrder diagnose(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.diagnose();
        return save(order);
    }

    @Transactional
    public RepairOrder approve(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.approve();
        return save(order);
    }

    @Transactional
    public RepairOrder assignMechanic(long orderId, long mechanicId) {
        RepairOrder order = getOrder(orderId);
        Mechanic mechanic = mechanicRepository.findById(mechanicId)
                .orElseThrow(() -> new MechanicNotFoundException(mechanicId));
        order.assignMechanic(mechanic);
        return save(order);
    }

    @Transactional
    public RepairOrder startProgress(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.startProgress();
        return save(order);
    }

    @Transactional
    public RepairOrder completeJob(long orderId, long jobId) {
        RepairOrder order = getOrder(orderId);
        order.getJobs().stream()
                .filter(job -> job.getId() != null && job.getId() == jobId)
                .findFirst()
                .orElseThrow(() -> new RepairJobNotFoundException(jobId));
        order.completeJob(jobId);
        return save(order);
    }

    /**
     * Completes an order in one write transaction:
     * load it, validate completion through the domain, calculate the commercial price,
     * and persist the final price, status and completion time together.
     *
     * <p>Any unchecked exception from loading, domain validation, pricing or persistence
     * rolls the transaction back. In particular, an unknown order or incomplete jobs
     * cause no save or partial database change.</p>
     */
    @Transactional
    public RepairOrder complete(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.validateForCompletion();
        PricingInput input = mapPricingInput(order);
        BigDecimal finalPrice = priceCalculator.calculate(input.base(), input.context());
        order.complete(finalPrice, clock.instant());
        return save(order);
    }

    @Transactional
    public RepairOrder cancel(long orderId) {
        RepairOrder order = getOrder(orderId);
        order.cancel();
        return save(order);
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

    private RepairOrder save(RepairOrder order) {
        try {
            RepairOrder savedOrder = repository.save(order);
            repository.flush();
            return savedOrder;
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw new ConcurrentOrderUpdateException(order.getId(), exception);
        }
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

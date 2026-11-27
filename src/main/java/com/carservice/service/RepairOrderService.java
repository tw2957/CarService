package com.carservice.service;

import com.carservice.domain.ClientDiscount;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.manager.CarManager;
import com.carservice.manager.MechanicManager;
import com.carservice.manager.RepairOrderManager;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRuleEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class RepairOrderService {
    public record JobRequest(
            String description,
            BigDecimal laborCost,
            BigDecimal partsCost
    ) {
    }

    private final RepairOrderManager repairOrderManager;
    private final CarManager carManager;
    private final PricingRuleEngine priceCalculator;
    private final MechanicManager mechanicManager;
    private final Clock clock;

    public RepairOrderService(
            RepairOrderManager repairOrderManager,
            CarManager carManager,
            PricingRuleEngine priceCalculator,
            MechanicManager mechanicManager,
            Clock clock
    ) {
        this.repairOrderManager = repairOrderManager;
        this.carManager = carManager;
        this.priceCalculator = priceCalculator;
        this.mechanicManager = mechanicManager;
        this.clock = clock;
    }

    /**
     * Creates an order in a write transaction.
     */
    @Transactional
    public RepairOrder createOrder(String vin, OrderPriority priority) {
        RepairOrder.requirePriority(priority);
        RepairOrder order = new RepairOrder(
                carManager.findByVin(vin)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "No registered car found for VIN '" + vin + "'")),
                priority,
                clock.instant()
        );
        return save(order);
    }

    public RepairOrder getOrder(long id) {
        return repairOrderManager.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        return repairOrderManager.findByStatus(status);
    }

    public List<RepairOrder> findByCarVin(String vin) {
        return repairOrderManager.findByCarVin(vin);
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
                            request.laborCost(),
                            request.partsCost()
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
        Mechanic mechanic = mechanicManager.findById(mechanicId)
                .orElseThrow(() -> new MechanicNotFoundException(mechanicId));
        if (canAssignMechanic(order) && repairOrderManager.existsByMechanicIdAndStatus(
                mechanicId, OrderStatus.IN_PROGRESS)) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        order.assignMechanic(mechanic);
        return save(order);
    }

    @Transactional
    public RepairOrder startProgress(long orderId) {
        RepairOrder order = getOrder(orderId);
        Mechanic mechanic = order.getMechanic();
        if (order.getStatus() == OrderStatus.APPROVED && mechanic != null
                && repairOrderManager.existsByMechanicIdAndStatus(
                        mechanic.getId(), OrderStatus.IN_PROGRESS)) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        order.startProgress();
        return save(order);
    }

    @Transactional
    public RepairOrder completeJob(long orderId, long jobId) {
        RepairOrder order = getOrder(orderId);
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
        return repairOrderManager.saveAndFlush(order);
    }

    private static boolean canAssignMechanic(RepairOrder order) {
        return order.getStatus() == OrderStatus.CREATED
                || order.getStatus() == OrderStatus.DIAGNOSED
                || order.getStatus() == OrderStatus.APPROVED;
    }

    private record PricingInput(PriceBreakdown base, PricingContext context) {
    }
}

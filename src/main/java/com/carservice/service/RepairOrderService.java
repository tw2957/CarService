package com.carservice.service;

import com.carservice.domain.ClientDiscount;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.exception.RepairJobNotFoundException;
import com.carservice.manager.CarManager;
import com.carservice.manager.MechanicManager;
import com.carservice.manager.RepairOrderManager;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRuleEngine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
        RepairOrder order = new RepairOrder(
                carManager.findByVin(vin)
                        .orElseThrow(() -> new CarNotFoundException(vin)),
                priority,
                clock.instant()
        );
        return save(order);
    }

    public RepairOrder getOrder(long id) {
        return repairOrderManager.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<RepairJob> getJobs(long orderId) {
        return getOrder(orderId).getJobs();
    }

    public List<RepairOrder> getOrders() {
        return repairOrderManager.findAll();
    }

    public RepairJob getJob(long orderId, long jobId) {
        return findJob(getOrder(orderId), jobId);
    }

    private RepairJob findJob(RepairOrder order, long jobId) {
        return order.getJobs().stream()
                .filter(job -> job.getId() != null && jobId == job.getId())
                .findFirst()
                .orElseThrow(() -> new RepairJobNotFoundException(jobId));
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        return repairOrderManager.findByStatus(status);
    }

    public Page<RepairOrder> getOrders(Pageable pageable, OrderStatus status) {
        Page<RepairOrder> orders = repairOrderManager.findPage(status, pageable);
        repairOrderManager.loadJobs(orders.getContent());
        return orders;
    }

    public List<RepairOrder> findByCarVin(String vin) {
        return repairOrderManager.findByCarVin(vin);
    }

    @Transactional
    public RepairJob addJob(long orderId, RepairJob job) {
        RepairOrder order = getOrder(orderId);
        int existingJobCount = order.getJobs().size();
        order.addJob(job);
        RepairOrder savedOrder = save(order);
        return createdJobs(savedOrder, existingJobCount, 1).get(0);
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
    public List<RepairJob> addJobs(long orderId, List<JobRequest> requests) {
        if (requests == null) {
            throw new IllegalArgumentException("Job requests must not be null");
        }

        RepairOrder order = getOrder(orderId);
        int existingJobCount = order.getJobs().size();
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

        jobs.forEach(order::addJob);
        RepairOrder savedOrder = save(order);
        return createdJobs(savedOrder, existingJobCount, jobs.size());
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
        boolean mechanicBusy = repairOrderManager.existsByMechanicIdAndStatus(
                mechanicId, OrderStatus.IN_PROGRESS);
        order.assignMechanic(mechanic, mechanicBusy);
        return save(order);
    }

    @Transactional
    public RepairOrder startProgress(long orderId) {
        RepairOrder order = getOrder(orderId);
        Mechanic mechanic = order.getMechanic();
        boolean mechanicBusy = mechanic != null
                && repairOrderManager.existsByMechanicIdAndStatus(mechanic.getId(), OrderStatus.IN_PROGRESS);
        order.startProgress(mechanicBusy);
        return save(order);
    }

    @Transactional
    public RepairJob completeJob(long orderId, long jobId) {
        RepairOrder order = getOrder(orderId);
        findJob(order, jobId);
        order.completeJob(jobId);
        return findJob(save(order), jobId);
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

    private List<RepairJob> createdJobs(RepairOrder savedOrder, int existingJobCount, int expectedCount) {
        List<RepairJob> jobs = savedOrder.getJobs().stream()
                .skip(existingJobCount)
                .toList();
        if (jobs.size() != expectedCount) {
            throw new IllegalStateException("The saved order does not contain the expected newly created jobs");
        }
        return jobs;
    }

    private record PricingInput(PriceBreakdown base, PricingContext context) {
    }
}

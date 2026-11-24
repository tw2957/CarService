package com.carservice.domain;

import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import jakarta.persistence.*;

@Entity
@Table(name = "repair_orders", indexes = {
        @Index(name = "idx_repair_orders_status", columnList = "status"),
        @Index(name = "idx_repair_orders_car_id", columnList = "car_id"),
        @Index(name = "idx_repair_orders_mechanic_id", columnList = "mechanic_id")
})
public class RepairOrder {
    private static final int MONEY_SCALE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private OrderPriority priority;
    @OneToMany(mappedBy = "repairOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy
    private List<RepairJob> jobs;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mechanic_id")
    private Mechanic mechanic;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "final_price", precision = 12, scale = 2)
    private BigDecimal finalPrice;

    protected RepairOrder() {
        this.jobs = new ArrayList<>();
    }

    public RepairOrder(Long id, Car car, OrderPriority priority) {
        requirePriority(priority);
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Order id must be positive");
        }

        this.id = id;
        this.car = requireCar(car);
        this.priority = priority;
        this.status = OrderStatus.CREATED;
        this.jobs = new ArrayList<>();
        this.createdAt = Instant.now();
    }

    public RepairOrder(Car car, OrderPriority priority) {
        requirePriority(priority);
        this.car = requireCar(car);
        this.priority = priority;
        this.status = OrderStatus.CREATED;
        this.jobs = new ArrayList<>();
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void assignId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Order id must be positive");
        }
        if (this.id != null) {
            throw new IllegalStateException("Order id is already assigned");
        }
        this.id = id;
    }

    public Car getCar() {
        return car;
    }

    public OrderPriority getPriority() {
        return priority;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Mechanic getMechanic() { return mechanic; }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public BigDecimal getFinalPrice() {
        return finalPrice;
    }

    public List<RepairJob> getJobs() {
        return Collections.unmodifiableList(jobs);
    }

    public void addJob(RepairJob job) {
        checkMutable();
        if (status != OrderStatus.CREATED && status != OrderStatus.DIAGNOSED) {
            throw new IllegalStateException("Jobs can only be added to a created or diagnosed order");
        }
        if (job == null) {
            throw new IllegalArgumentException("Repair job must not be null");
        }
        if (job.getId() == null) {
            throw new IllegalArgumentException("Repair job id must not be null");
        }
        if (jobs.stream().anyMatch(existingJob -> existingJob.getId() != null
                && existingJob.getId().equals(job.getId()))) {
            throw new IllegalArgumentException("Repair job is already part of this order");
        }
        jobs.add(job);
        job.assignTo(this);
    }

    public void diagnose() {
        requireStatus(OrderStatus.CREATED, "Only a created order can be diagnosed");
        status = OrderStatus.DIAGNOSED;
    }

    public void approve() {
        if (status != OrderStatus.DIAGNOSED) {
            throw new IllegalStateException("Only a diagnosed order can be approved");
        }
        if (jobs.isEmpty()) {
            throw new IllegalStateException("An order must contain at least one job before approval");
        }
        status = OrderStatus.APPROVED;
    }

    public void assignMechanic(Mechanic mechanic) {
        if (status != OrderStatus.CREATED
                && status != OrderStatus.DIAGNOSED
                && status != OrderStatus.APPROVED) {
            throw new IllegalStateException(
                    "A mechanic can only be assigned to a created, diagnosed, or approved order");
        }
        if (mechanic == null) {
            throw new IllegalArgumentException("Mechanic must not be null");
        }
        Mechanic candidate = mechanic;
        if (candidate.isBusy()) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        this.mechanic = candidate;
    }

    public void startProgress() {
        requireStatus(OrderStatus.APPROVED, "Only an approved order can start progress");
        if (mechanic == null) {
            throw new IllegalStateException("An order must have an assigned mechanic before starting");
        }
        if (mechanic.isBusy()) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        mechanic.assignOrder(this);
        status = OrderStatus.IN_PROGRESS;
    }

    public void completeJob(Long jobId) {
        requireStatus(OrderStatus.IN_PROGRESS, "A repair job can only be completed for an in-progress order");
        if (jobId == null) {
            throw new IllegalArgumentException("Repair job id must not be null");
        }
        RepairJob job = jobs.stream()
                .filter(existingJob -> existingJob.getId().equals(jobId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Repair job does not belong to this order"));
        job.markAsCompleted();
    }

    public void complete() {
        requireStatus(OrderStatus.IN_PROGRESS, "Only an in-progress order can be completed");
        validateJobsCompleted();
        status = OrderStatus.COMPLETED;
        completedAt = Instant.now();
    }

    public void validateForCompletion() {
        requireStatus(OrderStatus.IN_PROGRESS, "Only an in-progress order can be completed");
        validateJobsCompleted();
    }

    private void validateJobsCompleted() {
        if (jobs.stream().anyMatch(job -> !job.isCompleted())) {
            throw new IllegalStateException("All repair jobs must be completed first");
        }
    }

    public void complete(BigDecimal finalPrice) {
        if (finalPrice == null) {
            throw new IllegalArgumentException("Final price must not be null");
        }
        if (finalPrice.signum() < 0) {
            throw new IllegalArgumentException("Final price must not be negative");
        }
        complete();
        this.finalPrice = finalPrice.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public void complete(BigDecimal finalPrice, Instant completedAt) {
        if (completedAt == null) {
            throw new IllegalArgumentException("Completion time must not be null");
        }
        complete(finalPrice);
        this.completedAt = completedAt;
    }

    public void cancel() {
        if (status != OrderStatus.CREATED
                && status != OrderStatus.DIAGNOSED
                && status != OrderStatus.APPROVED) {
            throw new IllegalStateException("Only a created, diagnosed, or approved order can be cancelled");
        }
        status = OrderStatus.CANCELLED;
    }

    public BigDecimal calculatePartsSubtotal() {
        return jobs.stream()
                .map(RepairJob::getPartsCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateLaborSubtotal() {
        return jobs.stream()
                .map(RepairJob::getLaborCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateBaseTotal() {
        return calculatePartsSubtotal()
                .add(calculateLaborSubtotal())
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private void checkMutable() {
        if (status == OrderStatus.COMPLETED || status == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Completed or cancelled orders cannot be modified");
        }
    }

    private void requireStatus(OrderStatus expected, String message) {
        if (status != expected) {
            throw new IllegalStateException(message);
        }
    }

    private static Car requireCar(Car value) {
        if (value == null) {
            throw new IllegalArgumentException("Order car must not be null");
        }
        return value;
    }

    public static OrderPriority requirePriority(OrderPriority value) {
        if (value == null) {
            throw new IllegalArgumentException("Order priority must not be null");
        }
        return value;
    }
}

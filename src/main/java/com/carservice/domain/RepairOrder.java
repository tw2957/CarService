package com.carservice.domain;

import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RepairOrder {
    private static final int MONEY_SCALE = 2;

    private Long id;
    private Car car;
    private OrderPriority priority;
    private List<RepairJob> jobs;
    private OrderStatus status;
    private Mechanic mechanic;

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
    }

    public Long getId() {
        return id;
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
        if (jobs.stream().anyMatch(job -> !job.isCompleted())) {
            throw new IllegalStateException("All repair jobs must be completed first");
        }
        status = OrderStatus.COMPLETED;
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

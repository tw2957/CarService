package com.carservice.domain;

import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class Order {
    private static final int MONEY_SCALE = 2;

    private final Long id;
    private final Car car;
    private final OrderPriority priority;
    private final List<RepairJob> jobs;
    private OrderStatus status;
    private Mechanic mechanic;

    Order(Long id, Car car, OrderPriority priority) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Order id must be positive");
        }

        this.id = id;
        this.car = Objects.requireNonNull(car, "Order car must not be null");
        this.priority = Objects.requireNonNull(priority, "Order priority must not be null");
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

    public Mechanic getMechanic() {
        return mechanic;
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
        if (jobs.stream().anyMatch(existingJob -> existingJob == job)) {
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
        Mechanic candidate = Objects.requireNonNull(mechanic, "Mechanic must not be null");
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
        mechanic.occupy();
        status = OrderStatus.IN_PROGRESS;
    }

    public void completeJob(RepairJob job) {
        requireStatus(OrderStatus.IN_PROGRESS, "A repair job can only be completed for an in-progress order");
        if (job == null) {
            throw new IllegalArgumentException("Repair job must not be null");
        }
        if (jobs.stream().noneMatch(existingJob -> existingJob == job)) {
            throw new IllegalArgumentException("Repair job does not belong to this order");
        }
        job.markAsCompleted();
    }

    public void complete() {
        requireStatus(OrderStatus.IN_PROGRESS, "Only an in-progress order can be completed");
        if (jobs.stream().anyMatch(job -> !job.isCompleted())) {
            throw new IllegalStateException("All repair jobs must be completed first");
        }
        mechanic.release();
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

    public BigDecimal calculateTotal() {
        return calculateTotalFor(priority, car.getOwner().getDiscount());
    }

    public BigDecimal calculateTotalFor(OrderPriority priority) {
        return calculateTotalFor(priority, ClientDiscount.NONE);
    }

    public BigDecimal calculateTotalFor(OrderPriority priority, ClientDiscount discount) {
        if (priority == null) {
            throw new IllegalArgumentException("Order priority must not be null");
        }
        if (discount == null) {
            throw new IllegalArgumentException("Client discount must not be null");
        }
        return jobs.stream()
                .map(job -> job.calculateCost(priority, discount))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateTotalWithoutDiscount() {
        return calculateTotalFor(priority, ClientDiscount.NONE);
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
}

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

    public Order(Long id, Car car, OrderPriority priority) {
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
        jobs.add(Objects.requireNonNull(job, "Repair job must not be null"));
    }

    public void diagnose() {
        requireStatus(OrderStatus.CREATED, "Only a created order can be diagnosed");
        status = OrderStatus.DIAGNOSED;
    }

    public void approve() {
        if (status != OrderStatus.CREATED && status != OrderStatus.DIAGNOSED) {
            throw new IllegalStateException("Only a created or diagnosed order can be approved");
        }
        if (jobs.isEmpty()) {
            throw new IllegalStateException("An order must contain at least one job before approval");
        }
        status = OrderStatus.APPROVED;
    }

    public void assignMechanic(Mechanic mechanic) {
        checkMutable();
        Mechanic candidate = Objects.requireNonNull(mechanic, "Mechanic must not be null");
        if (candidate.isBusy()) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        if (this.mechanic != null && this.mechanic != candidate && this.mechanic.isBusy()) {
            this.mechanic.release();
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
        if (mechanic != null && mechanic.isBusy()) {
            mechanic.release();
        }
        status = OrderStatus.CANCELLED;
    }

    public BigDecimal calculateTotal() {
        return jobs.stream()
                .map(job -> job.calculateCost(priority))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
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
}

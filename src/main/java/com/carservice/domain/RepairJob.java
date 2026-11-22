package com.carservice.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.util.concurrent.atomic.AtomicLong;

public class RepairJob {
    private static final int MONEY_SCALE = 2;
    private static final AtomicLong ID_SEQUENCE = new AtomicLong();

    private Long id;
    private String description;
    private BigDecimal partsCost;
    private BigDecimal laborCost;
    private boolean completed;

    protected RepairJob() {
    }

    public RepairJob(long id, String description, BigDecimal partsCost, BigDecimal laborCost) {
        if (id <= 0) {
            throw new IllegalArgumentException("Repair job id must be positive");
        }
        this.id = id;
        this.description = requireNonBlank(description, "Repair job description");
        this.partsCost = requireNonNegative(partsCost, "Parts cost");
        this.laborCost = requireNonNegative(laborCost, "Labor cost");
    }

    public RepairJob(String description, BigDecimal partsCost, BigDecimal laborCost) {
        this(ID_SEQUENCE.incrementAndGet(), description, partsCost, laborCost);
    }

    public Long getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPartsCost() {
        return partsCost;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public boolean isCompleted() {
        return completed;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RepairJob repairJob)) {
            return false;
        }
        return id != null && id.equals(repairJob.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : Long.hashCode(id);
    }

    void markAsCompleted() {
        if (completed) {
            throw new IllegalStateException("Repair job is already completed");
        }
        completed = true;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(fieldName + " must not be negative");
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}

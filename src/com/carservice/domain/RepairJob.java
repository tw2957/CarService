package com.carservice.domain;

import com.carservice.domain.enums.OrderPriority;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class RepairJob {
    private static final BigDecimal URGENT_LABOR_MARKUP = new BigDecimal("1.20");
    private static final int MONEY_SCALE = 2;

    private final String description;
    private final BigDecimal partsCost;
    private final BigDecimal laborCost;
    private boolean completed;

    public RepairJob(String description, BigDecimal partsCost, BigDecimal laborCost) {
        this.description = requireNonBlank(description, "Repair job description");
        this.partsCost = requireNonNegative(partsCost, "Parts cost");
        this.laborCost = requireNonNegative(laborCost, "Labor cost");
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

    void markAsCompleted() {
        if (completed) {
            throw new IllegalStateException("Repair job is already completed");
        }
        completed = true;
    }

    public BigDecimal calculateCost(OrderPriority priority) {
        return calculateCost(priority, ClientDiscount.NONE);
    }

    public BigDecimal calculateCost(OrderPriority priority, ClientDiscount discount) {
        if (discount == null) {
            throw new IllegalArgumentException("Client discount must not be null");
        }
        BigDecimal discountedParts = partsCost.multiply(discount.partsMultiplier());
        BigDecimal discountedLabor = calculateLaborCost(priority)
                .multiply(discount.laborMultiplier());
        return discountedParts.add(discountedLabor)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateLaborCost(OrderPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Order priority must not be null");
        }

        BigDecimal adjustedLaborCost = priority == OrderPriority.URGENT
                ? laborCost.multiply(URGENT_LABOR_MARKUP)
                : laborCost;

        return adjustedLaborCost.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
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

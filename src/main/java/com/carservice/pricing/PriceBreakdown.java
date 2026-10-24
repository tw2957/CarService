package com.carservice.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class PriceBreakdown {
    private static final int MONEY_SCALE = 2;

    private final BigDecimal parts;
    private final BigDecimal labor;

    public PriceBreakdown(BigDecimal parts, BigDecimal labor) {
        this.parts = normalizeNonNegative(parts, "Parts");
        this.labor = normalizeNonNegative(labor, "Labor");
    }

    public BigDecimal parts() {
        return parts;
    }

    public BigDecimal labor() {
        return labor;
    }

    public BigDecimal total() {
        return parts.add(labor).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public PriceBreakdown withParts(BigDecimal newParts) {
        return new PriceBreakdown(newParts, labor);
    }

    public PriceBreakdown withLabor(BigDecimal newLabor) {
        return new PriceBreakdown(parts, newLabor);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PriceBreakdown that)) {
            return false;
        }
        return parts.equals(that.parts) && labor.equals(that.labor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(parts, labor);
    }

    @Override
    public String toString() {
        return "PriceBreakdown{" +
                "parts=" + parts +
                ", labor=" + labor +
                '}';
    }

    private static BigDecimal normalizeNonNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(fieldName + " must not be negative");
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}

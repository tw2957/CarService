package com.carservice.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PricingContext {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int PERCENT_SCALE = 2;

    private final boolean urgent;
    private final BigDecimal laborDiscountPercent;
    private final BigDecimal partsDiscountPercent;

    public PricingContext(
            boolean urgent,
            BigDecimal laborDiscountPercent,
            BigDecimal partsDiscountPercent
    ) {
        this.urgent = urgent;
        this.laborDiscountPercent = normalizePercent(laborDiscountPercent, "Labor discount percent");
        this.partsDiscountPercent = normalizePercent(partsDiscountPercent, "Parts discount percent");
    }

    public static PricingContext regular() {
        return new PricingContext(false, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public boolean urgent() {
        return urgent;
    }

    public BigDecimal laborDiscountPercent() {
        return laborDiscountPercent;
    }

    public BigDecimal partsDiscountPercent() {
        return partsDiscountPercent;
    }

    private static BigDecimal normalizePercent(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException(fieldName + " must be between 0 and 100");
        }
        return value.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
    }
}

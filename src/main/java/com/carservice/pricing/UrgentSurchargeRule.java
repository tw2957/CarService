package com.carservice.pricing;

import java.math.BigDecimal;

public final class UrgentSurchargeRule implements PricingRule {
    private static final BigDecimal URGENT_LABOR_MULTIPLIER = new BigDecimal("1.20");

    @Override
    public PriceBreakdown apply(PriceBreakdown current, PricingContext context) {
        if (current == null) {
            throw new IllegalArgumentException("Current price breakdown must not be null");
        }
        if (context == null) {
            throw new IllegalArgumentException("Pricing context must not be null");
        }
        if (!context.urgent()) {
            return current;
        }
        return current.withLabor(current.labor().multiply(URGENT_LABOR_MULTIPLIER));
    }
}

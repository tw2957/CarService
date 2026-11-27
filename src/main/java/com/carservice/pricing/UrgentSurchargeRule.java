package com.carservice.pricing;

import java.math.BigDecimal;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public final class UrgentSurchargeRule implements PricingRule {
    private static final BigDecimal URGENT_LABOR_MULTIPLIER = new BigDecimal("1.20");

    @Override
    public PriceBreakdown apply(PriceBreakdown current, PricingContext context) {
        if (!context.urgent()) {
            return current;
        }
        return current.withLabor(current.labor().multiply(URGENT_LABOR_MULTIPLIER));
    }
}

package com.carservice.pricing;

public interface PricingRule {
    /**
     * Implementations must be stateless and must not mutate their arguments.
     */
    PriceBreakdown apply(PriceBreakdown current, PricingContext context);
}

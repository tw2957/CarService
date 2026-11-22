package com.carservice.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PricingRuleEngine {
    private static final int MONEY_SCALE = 2;

    private final List<PricingRule> rules;
    private final BigDecimal minimumPrice;

    public PricingRuleEngine(List<PricingRule> rules, BigDecimal minimumPrice) {
        if (rules == null) {
            throw new IllegalArgumentException("Pricing rules must not be null");
        }
        if (rules.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Pricing rules must not contain null elements");
        }
        if (minimumPrice == null) {
            throw new IllegalArgumentException("Minimum price must not be null");
        }
        if (minimumPrice.signum() < 0) {
            throw new IllegalArgumentException("Minimum price must not be negative");
        }
        this.rules = List.copyOf(new ArrayList<>(rules));
        this.minimumPrice = minimumPrice.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public PriceBreakdown applyRules(PriceBreakdown base, PricingContext context) {
        validateArguments(base, context);
        return rules.stream().reduce(
                base,
                (current, rule) -> {
                    PriceBreakdown next = rule.apply(current, context);
                    if (next == null) {
                        throw new IllegalStateException(
                                "Pricing rule " + rule.getClass().getName() + " returned null"
                        );
                    }
                    return next;
                },
                (left, right) -> right
        );
    }

    public BigDecimal calculate(PriceBreakdown base, PricingContext context) {
        BigDecimal total = applyRules(base, context).total();
        return total.max(minimumPrice).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static void validateArguments(PriceBreakdown base, PricingContext context) {
        if (base == null) {
            throw new IllegalArgumentException("Base price breakdown must not be null");
        }
        if (context == null) {
            throw new IllegalArgumentException("Pricing context must not be null");
        }
    }
}

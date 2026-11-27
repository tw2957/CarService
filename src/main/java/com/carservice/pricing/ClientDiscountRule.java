package com.carservice.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public final class ClientDiscountRule implements PricingRule {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    @Override
    public PriceBreakdown apply(PriceBreakdown current, PricingContext context) {
        BigDecimal laborMultiplier = ONE_HUNDRED.subtract(context.laborDiscountPercent())
                .divide(ONE_HUNDRED, 6, RoundingMode.HALF_UP);
        BigDecimal partsMultiplier = ONE_HUNDRED.subtract(context.partsDiscountPercent())
                .divide(ONE_HUNDRED, 6, RoundingMode.HALF_UP);

        return new PriceBreakdown(
                current.parts().multiply(partsMultiplier),
                current.labor().multiply(laborMultiplier)
        );
    }
}

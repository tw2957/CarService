package com.carservice.unit;

import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.UrgentSurchargeRule;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class UrgentSurchargeRuleTest {
    private final UrgentSurchargeRule rule = new UrgentSurchargeRule();

    @ParameterizedTest
    @CsvSource({
            "100.00, 50.00, 100.00, 60.00",
            "155.50, 125.00, 155.50, 150.00",
            "0.00, 0.00, 0.00, 0.00"
    })
    void urgentContextIncreasesLaborOnly(
            String parts,
            String labor,
            String expectedParts,
            String expectedLabor
    ) {
        // Given
        PriceBreakdown current = new PriceBreakdown(new BigDecimal(parts), new BigDecimal(labor));
        PricingContext context = new PricingContext(true, BigDecimal.ZERO, BigDecimal.ZERO);

        // When
        PriceBreakdown result = rule.apply(current, context);

        // Then
        assertEquals(new BigDecimal(expectedParts), result.parts());
        assertEquals(new BigDecimal(expectedLabor), result.labor());
    }

    @ParameterizedTest
    @CsvSource({
            "100.00, 50.00",
            "155.50, 125.00",
            "0.00, 0.00"
    })
    void nonUrgentContextLeavesPartsAndLaborUnchanged(String parts, String labor) {
        // Given
        PriceBreakdown current = new PriceBreakdown(new BigDecimal(parts), new BigDecimal(labor));
        PricingContext context = PricingContext.regular();

        // When
        PriceBreakdown result = rule.apply(current, context);

        // Then
        assertEquals(current, result);
    }
}

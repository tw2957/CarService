package com.carservice.unit;

import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class ClientDiscountRuleTest {
    private final ClientDiscountRule rule = new ClientDiscountRule();

    @ParameterizedTest
    @CsvSource({
            "100.00, 50.00, 0, 0, 100.00, 50.00",
            "100.00, 50.00, 100, 100, 0.00, 0.00",
            "100.00, 50.00, 50, 50, 50.00, 25.00",
            "155.50, 125.00, 10, 15, 139.95, 106.25"
    })
    void discountsApplyToTheirOwnComponent(
            String parts,
            String labor,
            String partsDiscount,
            String laborDiscount,
            String expectedParts,
            String expectedLabor
    ) {
        // Given
        PriceBreakdown current = new PriceBreakdown(new BigDecimal(parts), new BigDecimal(labor));
        PricingContext context = new PricingContext(
                false,
                new BigDecimal(laborDiscount),
                new BigDecimal(partsDiscount)
        );

        // When
        PriceBreakdown result = rule.apply(current, context);

        // Then
        assertEquals(new BigDecimal(expectedParts), result.parts());
        assertEquals(new BigDecimal(expectedLabor), result.labor());
    }

    @ParameterizedTest
    @CsvSource({
            "100.00, 50.00, 0, 50, 100.00, 25.00",
            "100.00, 50.00, 50, 0, 50.00, 50.00",
            "155.50, 125.00, 10, 15, 139.95, 106.25"
    })
    void laborAndPartsDiscountsDoNotTouchTheOtherComponent(
            String parts,
            String labor,
            String partsDiscount,
            String laborDiscount,
            String expectedParts,
            String expectedLabor
    ) {
        // Given
        PriceBreakdown current = new PriceBreakdown(new BigDecimal(parts), new BigDecimal(labor));
        PricingContext context = new PricingContext(
                false,
                new BigDecimal(laborDiscount),
                new BigDecimal(partsDiscount)
        );

        // When
        PriceBreakdown result = rule.apply(current, context);

        // Then
        assertEquals(new BigDecimal(expectedParts), result.parts());
        assertEquals(new BigDecimal(expectedLabor), result.labor());
    }
}

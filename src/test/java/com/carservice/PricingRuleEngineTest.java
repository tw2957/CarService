package com.carservice;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PriceBreakdown;
import com.carservice.pricing.PricingContext;
import com.carservice.pricing.PricingRule;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.pricing.UrgentSurchargeRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PricingRuleEngineTest {
    private static final PricingRule URGENT = new UrgentSurchargeRule();
    private static final PricingRule DISCOUNT = new ClientDiscountRule();

    @ParameterizedTest
    @CsvSource({
            "false, 0, 0, 280.50",
            "true, 0, 0, 305.50",
            "false, 15, 10, 246.20",
            "true, 15, 10, 267.45"
    })
    void calculatesExpectedCommercialPriceForStandardOrder(
            boolean urgent,
            String laborDiscount,
            String partsDiscount,
            String expected
    ) {
        // Given
        PricingRuleEngine calculator = calculator(List.of(URGENT, DISCOUNT), "0.00");
        PricingContext context = new PricingContext(
                urgent,
                new BigDecimal(laborDiscount),
                new BigDecimal(partsDiscount)
        );

        // When
        BigDecimal result = calculator.calculate(standardBase(), context);

        // Then
        assertEquals(new BigDecimal(expected), result);
    }

    @ParameterizedTest
    @CsvSource({
            "20.00, 50.00, 50.00",
            "50.00, 50.00, 50.00",
            "50.01, 50.00, 50.01",
            "0.00, 50.00, 50.00"
    })
    void appliesMinimumPriceAtExpectedBoundaries(
            String total,
            String minimum,
            String expected
    ) {
        // Given
        PricingRuleEngine calculator = calculator(List.of(), minimum);
        PricingContext context = PricingContext.regular();
        PriceBreakdown base = new PriceBreakdown(new BigDecimal(total), BigDecimal.ZERO);

        // When
        BigDecimal result = calculator.calculate(base, context);

        // Then
        assertEquals(new BigDecimal(expected), result);
    }

    @Test
    void appliesMinimumAfterAFullDiscount() {
        // Given
        PricingRuleEngine calculator = calculator(List.of(DISCOUNT), "50.00");
        PricingContext context = new PricingContext(
                false,
                new BigDecimal("100"),
                new BigDecimal("100")
        );

        // When
        BigDecimal result = calculator.calculate(standardBase(), context);

        // Then
        assertEquals(new BigDecimal("50.00"), result);
    }

    @Test
    void combinesUrgentAndDiscountRules() {
        // Given
        PricingRuleEngine calculator = calculator(List.of(URGENT, DISCOUNT), "0.00");
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );

        // When
        BigDecimal result = calculator.calculate(standardBase(), context);

        // Then
        assertEquals(new BigDecimal("267.45"), result);
    }

    @Test
    void eachRuleAloneProducesItsOwnCommercialAdjustment() {
        // Given
        PricingRuleEngine urgentCalculator = calculator(List.of(URGENT), "0.00");
        PricingRuleEngine discountCalculator = calculator(List.of(DISCOUNT), "0.00");
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );

        // When
        BigDecimal urgentTotal = urgentCalculator.calculate(standardBase(), context);
        BigDecimal discountTotal = discountCalculator.calculate(standardBase(), context);

        // Then
        assertEquals(new BigDecimal("305.50"), urgentTotal);
        assertEquals(new BigDecimal("246.20"), discountTotal);
    }

    @Test
    void fixedFeeAndDiscountOrderProducesDifferentTotals() {
        // Given
        PricingRule fee = (current, context) ->
                current.withLabor(current.labor().add(new BigDecimal("15.00")));
        PricingContext context = new PricingContext(
                false,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingRuleEngine feeThenDiscount = calculator(List.of(fee, DISCOUNT), "0.00");
        PricingRuleEngine discountThenFee = calculator(List.of(DISCOUNT, fee), "0.00");

        // When
        BigDecimal first = feeThenDiscount.calculate(standardBase(), context);
        BigDecimal second = discountThenFee.calculate(standardBase(), context);

        // Then
        assertEquals(new BigDecimal("258.95"), first);
        assertEquals(new BigDecimal("261.20"), second);
    }

    @Test
    void urgentSurchargeAndDiscountOrderProducesSameResultForStandardValues() {
        // Given
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingRuleEngine urgentThenDiscount = calculator(List.of(URGENT, DISCOUNT), "0.00");
        PricingRuleEngine discountThenUrgent = calculator(List.of(DISCOUNT, URGENT), "0.00");

        // When
        BigDecimal first = urgentThenDiscount.calculate(standardBase(), context);
        BigDecimal second = discountThenUrgent.calculate(standardBase(), context);

        // Then
        // These percentages commute for these values; each intermediate result remains exactly representable to cents.
        assertEquals(new BigDecimal("267.45"), first);
        assertEquals(first, second);
    }

    @Test
    void acceptsANewRuleThroughALambdaWithoutChangingTheCalculator() {
        // Given
        PricingRule fee = (current, context) ->
                current.withLabor(current.labor().add(new BigDecimal("15.00")));
        PricingRuleEngine calculator = calculator(List.of(fee), "0.00");

        // When
        BigDecimal result = calculator.calculate(standardBase(), PricingContext.regular());

        // Then
        assertEquals(new BigDecimal("295.50"), result);
    }

    @Test
    void rejectsNullRuleList() {
        // Given
        List<PricingRule> rules = null;

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PricingRuleEngine(rules, BigDecimal.ZERO)
        );

        // Then
        assertEquals("Pricing rules must not be null", exception.getMessage());
    }

    @Test
    void rejectsNullRuleElement() {
        // Given
        List<PricingRule> rules = new ArrayList<>(List.of(URGENT));
        rules.add(null);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PricingRuleEngine(rules, BigDecimal.ZERO)
        );

        // Then
        assertEquals("Pricing rules must not contain null elements", exception.getMessage());
    }

    @Test
    void rejectsNegativeMinimumPrice() {
        // Given
        BigDecimal minimumPrice = new BigDecimal("-0.01");

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new PricingRuleEngine(List.of(), minimumPrice)
        );

        // Then
        assertEquals("Minimum price must not be negative", exception.getMessage());
    }

    @Test
    void defensivelyCopiesOriginalRuleList() {
        // Given
        List<PricingRule> rules = new ArrayList<>();
        PricingRuleEngine calculator = calculator(rules, "0.00");

        // When
        rules.add(URGENT);
        BigDecimal result = calculator.calculate(standardBase(), PricingContext.regular());

        // Then
        assertEquals(new BigDecimal("280.50"), result);
    }

    @Test
    void repeatedCalculationsWithSameInputReturnEqualResults() {
        // Given
        PricingRuleEngine calculator = calculator(List.of(URGENT, DISCOUNT), "50.00");
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );

        // When
        BigDecimal first = calculator.calculate(standardBase(), context);
        BigDecimal second = calculator.calculate(standardBase(), context);

        // Then
        assertEquals(first, second);
    }

    @Test
    void throwsWhenRuleReturnsNull() {
        // Given
        PricingRule nullRule = new PricingRule() {
            @Override
            public PriceBreakdown apply(PriceBreakdown current, PricingContext context) {
                return null;
            }
        };
        PricingRuleEngine engine = calculator(List.of(nullRule), "0.00");

        // When
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> engine.calculate(standardBase(), PricingContext.regular())
        );

        // Then
        assertEquals(
                "Pricing rule " + nullRule.getClass().getName() + " returned null",
                exception.getMessage()
        );
    }

    @Test
    void doesNotModifyInputs() {
        // Given
        PriceBreakdown base = standardBase();
        PriceBreakdown originalBase = base;
        PricingContext context = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingContext originalContext = context;
        PricingRuleEngine engine = calculator(List.of(URGENT, DISCOUNT), "0.00");

        // When
        engine.calculate(base, context);

        // Then
        assertEquals(originalBase, base);
        assertEquals(originalContext.urgent(), context.urgent());
        assertEquals(originalContext.laborDiscountPercent(), context.laborDiscountPercent());
        assertEquals(originalContext.partsDiscountPercent(), context.partsDiscountPercent());
    }

    @Test
    void reusesEngineWithDifferentContextsWithoutCrossCallState() {
        // Given
        PricingRuleEngine engine = calculator(List.of(URGENT, DISCOUNT), "0.00");
        PricingContext urgentContext = new PricingContext(
                true,
                new BigDecimal("15"),
                new BigDecimal("10")
        );
        PricingContext regularContext = PricingContext.regular();

        // When
        BigDecimal urgentResult = engine.calculate(standardBase(), urgentContext);
        BigDecimal regularResult = engine.calculate(standardBase(), regularContext);

        // Then
        assertEquals(new BigDecimal("267.45"), urgentResult);
        assertEquals(new BigDecimal("280.50"), regularResult);
    }

    private static PriceBreakdown standardBase() {
        RepairOrder order = TestFixtures.orderWithTwoStandardJobs();
        return new PriceBreakdown(
                order.calculatePartsSubtotal(),
                order.calculateLaborSubtotal()
        );
    }

    private static PricingRuleEngine calculator(List<PricingRule> rules, String minimumPrice) {
        return new PricingRuleEngine(rules, new BigDecimal(minimumPrice));
    }
}

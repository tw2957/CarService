# Pricing Rule Engine Contract

`PricingRuleEngine` is a deterministic, immutable pricing pipeline. It has no
I/O and may be reused safely for repeated calls and by multiple threads.

## Inputs

- `PriceBreakdown` must be non-null and contain non-negative parts and labor
  amounts.
- `PricingContext` must be non-null. Its urgent flag is boolean and both
  discount percentages must be in the inclusive range `0..100`.
- The rule list must be non-null and must not contain null elements. The engine
  keeps a defensive copy and applies rules in list order.
- The minimum price must be non-null and non-negative.

Invalid constructor or method inputs are rejected with
`IllegalArgumentException` and a message identifying the invalid value.

## Processing and result

Each rule receives the current immutable breakdown and context and returns a
new breakdown. The engine checks the result after every rule; a null result
causes `IllegalStateException` whose message includes the rule class name.
Breakdown values are normalized to scale 2 using `RoundingMode.HALF_UP` after
each rule. `calculate` applies the minimum-price floor last.

The calculated result is a `BigDecimal` with scale 2 and `HALF_UP` rounding. It
is never below the configured minimum price.

## Mutability and repeated calls

The engine, `PriceBreakdown`, and `PricingContext` are immutable. Pricing rules
must be stateless and must not mutate their arguments. A call must not modify
the input breakdown or context. Calling the engine repeatedly with the same
inputs produces the same result, and calls with different contexts do not share
state.

## Rule order

The standard order is urgent surcharge, client discount, then the minimum
price floor. Pure percentage multipliers commute mathematically, although
intermediate cent rounding can matter. Fixed amounts and other non-percentage
rules generally do not commute with percentage discounts, so their position in
the list is part of the pricing policy.

package com.carservice.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class ClientDiscount {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MONEY_SCALE = 2;

    public static final ClientDiscount NONE = new ClientDiscount(BigDecimal.ZERO, BigDecimal.ZERO);

    private final BigDecimal laborPercent;
    private final BigDecimal partsPercent;

    public ClientDiscount(BigDecimal laborPercent, BigDecimal partsPercent) {
        this.laborPercent = requirePercent(laborPercent, "Labor discount");
        this.partsPercent = requirePercent(partsPercent, "Parts discount");
    }

    public BigDecimal getLaborPercent() {
        return laborPercent;
    }

    public BigDecimal getPartsPercent() {
        return partsPercent;
    }

    BigDecimal laborMultiplier() {
        return ONE_HUNDRED.subtract(laborPercent)
                .divide(ONE_HUNDRED, MONEY_SCALE + 2, RoundingMode.HALF_UP);
    }

    BigDecimal partsMultiplier() {
        return ONE_HUNDRED.subtract(partsPercent)
                .divide(ONE_HUNDRED, MONEY_SCALE + 2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ClientDiscount that)) {
            return false;
        }
        return laborPercent.equals(that.laborPercent)
                && partsPercent.equals(that.partsPercent);
    }

    @Override
    public int hashCode() {
        return Objects.hash(laborPercent, partsPercent);
    }

    @Override
    public String toString() {
        return "ClientDiscount{" +
                "laborPercent=" + laborPercent +
                ", partsPercent=" + partsPercent +
                '}';
    }

    private static BigDecimal requirePercent(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException(fieldName + " must be between 0 and 100");
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}

package com.carservice.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ClientDiscount {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MONEY_SCALE = 2;

    public static final ClientDiscount NONE = new ClientDiscount(BigDecimal.ZERO, BigDecimal.ZERO);

    @Column(name = "labor_discount_percent", precision = 5, scale = 2)
    private BigDecimal laborPercent;
    @Column(name = "parts_discount_percent", precision = 5, scale = 2)
    private BigDecimal partsPercent;

    protected ClientDiscount() {
    }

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

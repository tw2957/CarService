package com.carservice.repository;

import java.math.BigDecimal;

public interface ClientOrderTotal {
    Long getClientId();

    String getClientName();

    BigDecimal getTotalFinalPrice();
}

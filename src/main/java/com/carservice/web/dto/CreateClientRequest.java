package com.carservice.web.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Omitting all corporate fields creates a regular client; otherwise company name
 * and both discount percentages must be supplied.
 */
public record CreateClientRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String phone,
        @NotBlank
        @Email
        @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        @Size(max = 255) String email,
        @Size(max = 255) String companyName,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal laborDiscountPercent,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal partsDiscountPercent
) {
    @AssertTrue(message = "company name and both discount percentages must be provided together")
    public boolean isCorporateFieldsComplete() {
        boolean noCorporateFields = companyName == null
                && laborDiscountPercent == null
                && partsDiscountPercent == null;
        return noCorporateFields
                || (companyName != null && !companyName.isBlank()
                && laborDiscountPercent != null
                && partsDiscountPercent != null);
    }
}

package com.carservice.domain;

import jakarta.persistence.*;

@Entity
@DiscriminatorValue("CORPORATE")
public class CorporateClient extends Client {
    @Column(name = "company_name")
    private String companyName;
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "laborPercent", column = @Column(name = "labor_discount_percent", precision = 5, scale = 2)),
            @AttributeOverride(name = "partsPercent", column = @Column(name = "parts_discount_percent", precision = 5, scale = 2))
    })
    private ClientDiscount discount;

    protected CorporateClient() {
    }

    public CorporateClient(
            long id,
            String name,
            String phone,
            String email,
            String companyName,
            ClientDiscount discount
    ) {
        super(id, name, phone, email);
        if (companyName == null || companyName.isBlank()) {
            throw new IllegalArgumentException("Company name must not be null or blank");
        }
        if (discount == null) {
            throw new IllegalArgumentException("Client discount must not be null");
        }
        this.companyName = companyName.trim();
        this.discount = discount;
    }

    public String getCompanyName() {
        return companyName;
    }

    @Override
    public ClientDiscount getDiscount() {
        return discount;
    }
}

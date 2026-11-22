package com.carservice.domain;

public class CorporateClient extends Client {
    private String companyName;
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

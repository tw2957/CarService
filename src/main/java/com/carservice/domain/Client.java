package com.carservice.domain;

public class Client {
    private long id;
    private String name;
    private String phone;
    private String email;

    protected Client() {
    }

    public Client(long id, String name, String phone, String email) {
        if (id <= 0) {
            throw new IllegalArgumentException("Client id must be positive");
        }

        this.id = id;
        this.name = requireNonBlank(name, "Client name");
        this.phone = requireNonBlank(phone, "Client phone");
        this.email = requireEmail(email);
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public ClientDiscount getDiscount() {
        return ClientDiscount.NONE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Client client)) {
            return false;
        }
        return id == client.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return "Client{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", phone='" + phone + '\'' +
                ", email='" + email + '\'' +
                '}';
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    private static String requireEmail(String value) {
        String email = requireNonBlank(value, "Client email");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Client email must be valid");
        }
        return email;
    }
}

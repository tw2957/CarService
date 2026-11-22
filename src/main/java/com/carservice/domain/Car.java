package com.carservice.domain;

import java.util.Locale;

public class Car {
    private String vin;
    private String brand;
    private String model;
    private int year;
    private Client owner;

    protected Car() {
    }

    public Car(String vin, String brand, String model, int year, Client owner) {
        this.vin = requireVin(vin);
        this.brand = requireNonBlank(brand, "Car brand");
        this.model = requireNonBlank(model, "Car model");
        if (year < 1886 || year > java.time.Year.now().getValue()) {
            throw new IllegalArgumentException("Car year must be between 1886 and the current year");
        }
        this.year = year;
        this.owner = requireOwner(owner);
    }

    public String getVin() {
        return vin;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public int getYear() {
        return year;
    }

    public Client getOwner() {
        return owner;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Car car)) {
            return false;
        }
        return vin.equals(car.vin);
    }

    @Override
    public int hashCode() {
        return vin.hashCode();
    }

    @Override
    public String toString() {
        return "Car{" +
                "vin='" + vin + '\'' +
                ", brand='" + brand + '\'' +
                ", model='" + model + '\'' +
                ", year=" + year +
                ", owner=" + owner +
                '}';
    }

    private static String requireVin(String value) {
        return requireNonBlank(value, "Car VIN").toUpperCase(Locale.ROOT);
    }

    private static Client requireOwner(Client value) {
        if (value == null) {
            throw new IllegalArgumentException("Car owner must not be null");
        }
        return value;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }
}

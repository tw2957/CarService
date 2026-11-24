package com.carservice.domain;

import java.util.Locale;
import jakarta.persistence.*;

@Entity
@Table(name = "cars", uniqueConstraints = @UniqueConstraint(name = "uk_cars_vin", columnNames = "vin"))
public class Car {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;
    @Column(name = "vin", nullable = false, length = 17)
    private String vin;
    @Column(name = "brand", nullable = false)
    private String brand;
    @Column(name = "model", nullable = false)
    private String model;
    @Column(name = "car_year", nullable = false)
    private int year;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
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

    public Long getId() {
        return id;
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

    // VIN is the immutable unique natural key for this entity.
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

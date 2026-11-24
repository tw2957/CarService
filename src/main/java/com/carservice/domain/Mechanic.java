package com.carservice.domain;

import com.carservice.domain.enums.OrderStatus;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "mechanics")
public class Mechanic {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;
    @Column(name = "name", nullable = false)
    private String name;
    @Column(name = "specialization", nullable = false)
    private String specialization;
    @OneToMany(mappedBy = "mechanic", fetch = FetchType.LAZY)
    private List<RepairOrder> assignedOrders = new ArrayList<>();

    protected Mechanic() {
    }

    public Mechanic(String name, String specialization) {
        this.name = requireNonBlank(name, "Mechanic name");
        this.specialization = requireNonBlank(specialization, "Mechanic specialization");
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSpecialization() {
        return specialization;
    }

    void assignOrder(RepairOrder order) {
        if (order == null) {
            throw new IllegalArgumentException("Assigned order must not be null");
        }
        if (assignedOrders.stream().noneMatch(existing -> existing == order)) {
            assignedOrders.add(order);
        }
    }

    public boolean isBusy() {
        return assignedOrders.stream()
                .anyMatch(order -> order.getStatus() == OrderStatus.IN_PROGRESS
                        && order.getMechanic() == this);
    }

    @Override
    public String toString() {
        return "Mechanic{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", specialization='" + specialization + '\'' +
                '}';
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }
}

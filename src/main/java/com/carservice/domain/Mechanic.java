package com.carservice.domain;

import com.carservice.domain.enums.OrderStatus;

import java.util.ArrayList;
import java.util.List;

public class Mechanic {
    private long id;
    private String name;
    private String specialization;
    private List<RepairOrder> assignedOrders = new ArrayList<>();

    protected Mechanic() {
    }

    public Mechanic(long id, String name, String specialization) {
        if (id <= 0) {
            throw new IllegalArgumentException("Mechanic id must be positive");
        }

        this.id = id;
        this.name = requireNonBlank(name, "Mechanic name");
        this.specialization = requireNonBlank(specialization, "Mechanic specialization");
    }

    public long getId() {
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
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Mechanic mechanic)) {
            return false;
        }
        return id == mechanic.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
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

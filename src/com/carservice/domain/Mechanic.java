package com.carservice.domain;

public final class Mechanic {
    private final long id;
    private final String name;
    private final String specialization;
    private boolean busy;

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

    public void occupy() {
        if (busy) {
            throw new IllegalStateException("Mechanic is already busy");
        }
        busy = true;
    }

    public void release() {
        if (!busy) {
            throw new IllegalStateException("Mechanic is not busy");
        }
        busy = false;
    }

    public boolean isBusy() {
        return busy;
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
                ", busy=" + busy +
                '}';
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }
}

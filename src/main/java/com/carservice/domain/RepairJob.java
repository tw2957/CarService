package com.carservice.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.atomic.AtomicLong;
import jakarta.persistence.*;

@Entity
@Table(name = "repair_jobs")
public class RepairJob {
    private static final int MONEY_SCALE = 2;
    private static final AtomicLong ID_SEQUENCE = new AtomicLong();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;
    @Column(name = "description", nullable = false)
    private String description;
    @Column(name = "parts_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal partsCost;
    @Column(name = "labor_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal laborCost;
    @Column(name = "completed", nullable = false)
    private boolean completed;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_order_id", nullable = false)
    private RepairOrder repairOrder;

    protected RepairJob() {
    }

    public RepairJob(long id, String description, BigDecimal partsCost, BigDecimal laborCost) {
        if (id <= 0) {
            throw new IllegalArgumentException("Repair job id must be positive");
        }
        this.id = id;
        this.description = requireNonBlank(description, "Repair job description");
        this.partsCost = requireNonNegative(partsCost, "Parts cost");
        this.laborCost = requireNonNegative(laborCost, "Labor cost");
    }

    public RepairJob(String description, BigDecimal partsCost, BigDecimal laborCost) {
        this(ID_SEQUENCE.incrementAndGet(), description, partsCost, laborCost);
    }

    public Long getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPartsCost() {
        return partsCost;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public boolean isCompleted() {
        return completed;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RepairJob repairJob)) {
            return false;
        }
        return id != null && id.equals(repairJob.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : Long.hashCode(id);
    }

    void markAsCompleted() {
        if (completed) {
            throw new IllegalStateException("Repair job is already completed");
        }
        completed = true;
    }

    void assignTo(RepairOrder repairOrder) {
        this.repairOrder = repairOrder;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
        return value.trim();
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(fieldName + " must not be negative");
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}

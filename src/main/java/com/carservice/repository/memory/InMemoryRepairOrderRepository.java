package com.carservice.repository.memory;

import com.carservice.domain.Car;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.repository.RepairOrderRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class InMemoryRepairOrderRepository implements RepairOrderRepository {
    private final Map<Long, RepairOrder> orders = new HashMap<>();
    private long sequence = 1;
    private long jobSequence = 1;

    @Override
    public RepairOrder save(RepairOrder order) {
        if (order == null) {
            throw new IllegalArgumentException("Repair order must not be null");
        }
        if (order.getId() == null) {
            setId(order, sequence++);
        }
        order.getJobs().stream()
                .filter(job -> job.getId() == null)
                .forEach(job -> setJobId(job, jobSequence++));
        orders.put(order.getId(), order);
        return order;
    }

    @Override
    public void flush() {
    }

    @Override
    public Optional<RepairOrder> findById(Long id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public List<RepairOrder> findAll() {
        return new ArrayList<>(orders.values());
    }

    @Override
    public List<RepairOrder> findByStatus(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Order status must not be null");
        }
        return orders.values().stream()
                .filter(order -> order.getStatus() == status)
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }

    @Override
    public List<RepairOrder> findByCarVin(String vin) {
        if (vin == null || vin.isBlank()) {
            return List.of();
        }
        return orders.values().stream()
                .filter(order -> vin.equals(order.getCar().getVin()))
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }

    private static void setId(RepairOrder order, long id) {
        try {
            java.lang.reflect.Field field = RepairOrder.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(order, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign repair order id", exception);
        }
    }

    private static void setJobId(com.carservice.domain.RepairJob job, long id) {
        try {
            java.lang.reflect.Field field = com.carservice.domain.RepairJob.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign repair job id", exception);
        }
    }

}

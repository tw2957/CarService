package com.carservice.manager;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.repository.RepairOrderRepository;
import com.carservice.service.OrderNotFoundException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RepairOrderManager {
    private final RepairOrderRepository repository;

    public RepairOrderManager(RepairOrderRepository repository) {
        this.repository = repository;
    }

    public RepairOrder save(RepairOrder order) {
        return repository.save(order);
    }

    public RepairOrder saveAndFlush(RepairOrder order) {
        RepairOrder savedOrder = repository.save(order);
        repository.flush();
        return savedOrder;
    }

    public RepairOrder getById(long id) {
        return repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<RepairOrder> findAll() {
        return repository.findAll();
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        return repository.findByStatus(status);
    }

    public List<RepairOrder> findByCarVin(String vin) {
        return repository.findByCarVin(vin);
    }
}

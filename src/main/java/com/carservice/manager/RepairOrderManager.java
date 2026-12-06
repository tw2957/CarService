package com.carservice.manager;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.repository.RepairOrderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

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
        try {
            RepairOrder savedOrder = repository.save(order);
            repository.flush();
            return savedOrder;
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw new ConcurrentOrderUpdateException(order.getId(), exception);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getMessage() != null
                    && exception.getMessage().contains("uq_repair_orders_mechanic_in_progress")) {
                throw new IllegalStateException("Mechanic is already busy", exception);
            }
            throw exception;
        }
    }

    public Optional<RepairOrder> findById(Long id) {
        return repository.findById(id);
    }

    public boolean existsById(Long id) {
        return repository.existsById(id);
    }

    public List<RepairOrder> findAll() {
        return repository.findAll();
    }

    public Page<RepairOrder> findPage(OrderStatus status, Pageable pageable) {
        return status == null
                ? repository.findAll(pageable)
                : repository.findPageByStatus(status, pageable);
    }

    public void loadJobs(List<RepairOrder> orders) {
        List<Long> orderIds = orders.stream()
                .map(RepairOrder::getId)
                .filter(Objects::nonNull)
                .toList();
        if (!orderIds.isEmpty()) {
            repository.findAllWithJobsByIdIn(orderIds);
        }
    }

    public List<RepairOrder> findByStatus(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Order status must not be null");
        }
        return repository.findByStatus(status);
    }

    public List<RepairOrder> findByCarVin(String vin) {
        String normalizedVin = CarManager.normalizeVin(vin);
        return normalizedVin.isEmpty() ? List.of() : repository.findByCarVin(normalizedVin);
    }

    public boolean existsByMechanicIdAndStatus(Long mechanicId, OrderStatus status) {
        return repository.existsByMechanicIdAndStatus(mechanicId, status);
    }
}

package com.carservice.repository;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;

import java.util.List;
import java.util.Optional;

/**
 * Stores and searches repair orders.
 *
 * <p>{@code findById} returns {@link Optional#empty()} when an order is missing.
 * List methods never return {@code null} and return copies that callers may modify.
 * {@code save(null)} throws {@link IllegalArgumentException}, and
 * {@code findByStatus(null)} throws {@link IllegalArgumentException}.</p>
 */
public interface RepairOrderRepository {
    RepairOrder save(RepairOrder order);

    void flush();

    Optional<RepairOrder> findById(Long id);

    List<RepairOrder> findAll();

    List<RepairOrder> findByStatus(OrderStatus status);

    List<RepairOrder> findByCarVin(String vin);

}

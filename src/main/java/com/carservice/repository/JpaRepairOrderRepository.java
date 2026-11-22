package com.carservice.repository;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JpaRepairOrderRepository extends RepairOrderRepository, JpaRepository<RepairOrder, Long> {
    @Override
    List<RepairOrder> findByStatus(OrderStatus status);
}

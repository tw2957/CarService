package com.carservice.repository;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JpaRepairOrderRepository extends RepairOrderRepository, JpaRepository<RepairOrder, Long> {
    @Override
    @EntityGraph(attributePaths = "jobs")
    Optional<RepairOrder> findById(Long id);

    @Override
    @EntityGraph(attributePaths = "jobs")
    List<RepairOrder> findAll();

    @Override
    @EntityGraph(attributePaths = "jobs")
    List<RepairOrder> findByStatus(OrderStatus status);

    @Override
    @Query("""
            select distinct order
            from RepairOrder order
            left join fetch order.jobs
            where order.car.vin = :vin
            """)
    List<RepairOrder> findByCarVin(@Param("vin") String vin);
}

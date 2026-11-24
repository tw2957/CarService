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
    @Query("select order from RepairOrder order where order.id = :id")
    Optional<RepairOrder> findById(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = "jobs")
    @Query("select distinct order from RepairOrder order")
    List<RepairOrder> findAll();

    @Override
    @EntityGraph(attributePaths = "jobs")
    @Query("select distinct order from RepairOrder order where order.status = :status")
    List<RepairOrder> findByStatus(@Param("status") OrderStatus status);

    @Override
    @Query("""
            select distinct order
            from RepairOrder order
            left join fetch order.jobs
            where order.car.vin = :vin
            """)
    List<RepairOrder> findByCarVin(@Param("vin") String vin);

    @Query(value = """
            select status as "status", count(*) as "orderCount"
            from repair_orders
            group by status
            order by status
            """, nativeQuery = true)
    List<OrderStatusCount> reportOrderCountsByStatus();

    @Query(value = """
            select c.id as "clientId",
                   c.name as "clientName",
                   cast(coalesce(sum(ro.final_price), 0) as numeric(12, 2)) as "totalFinalPrice"
            from clients c
            left join cars car on car.client_id = c.id
            left join repair_orders ro on ro.car_id = car.id
            group by c.id, c.name
            order by c.id
            """, nativeQuery = true)
    List<ClientOrderTotal> reportTotalFinalPriceByClient();
}

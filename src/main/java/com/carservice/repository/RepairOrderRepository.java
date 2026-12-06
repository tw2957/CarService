package com.carservice.repository;

import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RepairOrderRepository extends JpaRepository<RepairOrder, Long> {
    @Query("""
            SELECT COUNT(ro) > 0
            FROM RepairOrder ro
            WHERE ro.mechanic.id = :mechanicId
              AND ro.status = :status
            """)
    boolean existsByMechanicIdAndStatus(
            @Param("mechanicId") Long mechanicId,
            @Param("status") OrderStatus status
    );

    @EntityGraph(attributePaths = {"jobs", "car.owner", "mechanic"})
    Optional<RepairOrder> findById(Long id);

    @EntityGraph(attributePaths = {"jobs", "car.owner", "mechanic"})
    List<RepairOrder> findAll();

    @EntityGraph(attributePaths = {"car", "mechanic"})
    @Override
    Page<RepairOrder> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"jobs", "car.owner", "mechanic"})
    @Query("SELECT DISTINCT ro FROM RepairOrder ro WHERE ro.status = :status")
    List<RepairOrder> findByStatus(@Param("status") OrderStatus status);

    @EntityGraph(attributePaths = {"car", "mechanic"})
    @Query("SELECT ro FROM RepairOrder ro WHERE ro.status = :status")
    Page<RepairOrder> findPageByStatus(
            @Param("status") OrderStatus status,
            Pageable pageable
    );

    @Query("SELECT DISTINCT ro FROM RepairOrder ro LEFT JOIN FETCH ro.jobs WHERE ro.id IN :orderIds")
    List<RepairOrder> findAllWithJobsByIdIn(@Param("orderIds") List<Long> orderIds);

    @EntityGraph(attributePaths = {"jobs", "car.owner", "mechanic"})
    @Query("""
            SELECT DISTINCT ro
            FROM RepairOrder ro
            WHERE ro.car.vin = :vin
            """)
    List<RepairOrder> findByCarVin(@Param("vin") String vin);

    @Query(value = """
            SELECT status AS "status", COUNT(*) AS "orderCount"
            FROM repair_orders
            GROUP BY status
            ORDER BY status
            """, nativeQuery = true)
    List<OrderStatusCount> reportOrderCountsByStatus();

    @Query(value = """
            SELECT c.id AS "clientId",
                   c.name AS "clientName",
                   CAST(COALESCE(SUM(ro.final_price), 0) AS NUMERIC(12, 2)) AS "totalFinalPrice"
            FROM clients c
            LEFT JOIN cars car ON car.client_id = c.id
            LEFT JOIN repair_orders ro ON ro.car_id = car.id
            GROUP BY c.id, c.name
            ORDER BY c.id
            """, nativeQuery = true)
    List<ClientOrderTotal> reportTotalFinalPriceByClient();
}

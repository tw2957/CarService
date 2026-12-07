package com.carservice.integration;

import com.carservice.domain.RepairOrder;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.manager.CarManager;
import com.carservice.manager.RepairOrderManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class RepairOrderWebIntegrationTest extends AbstractIsolatedDatabaseTest {
    private final MockMvc mockMvc;
    private final JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private CarManager carManager;

    @MockitoSpyBean
    private RepairOrderManager repairOrderManager;

    @Autowired
    RepairOrderWebIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void orderAndJobRequestsPersistRowsAndDetachedGetEndpointsReturnDtos() throws Exception {
        // Given
        RegisteredCar car = registerCar("WEB00000000000001");

        // When
        MvcResult createOrderResponse = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"WEB00000000000001","priority":"NORMAL"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.carVin").value(car.vin()))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.jobs").isEmpty())
                .andExpect(header().exists("Location"))
                .andReturn();

        // Then
        long orderId = idFromLocation(createOrderResponse);
        assertEquals(1, count("SELECT COUNT(*) FROM repair_orders WHERE id = ?", orderId));
        assertEquals("CREATED", jdbcTemplate.queryForObject(
                "SELECT status FROM repair_orders WHERE id = ?",
                String.class,
                orderId
        ));

        // When
        MvcResult addJobResponse = mockMvc.perform(post("/api/orders/{orderId}/jobs", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Integration repair","laborCost":30.00,"partsCost":20.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Integration repair"))
                .andExpect(header().exists("Location"))
                .andReturn();

        // Then
        long jobId = idFromLocation(addJobResponse);
        assertEquals(1, count(
                "SELECT COUNT(*) FROM repair_jobs WHERE id = ? AND repair_order_id = ?",
                jobId,
                orderId
        ));

        mockMvc.perform(get("/api/orders/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carVin").value(car.vin()))
                .andExpect(jsonPath("$.jobs[0].description").value("Integration repair"));
        mockMvc.perform(get("/api/orders/{orderId}/jobs", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(jobId));
        mockMvc.perform(get("/api/orders/{orderId}/jobs/{jobId}", orderId, jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Integration repair"));
        mockMvc.perform(get("/api/orders")
                        .param("page", "0")
                        .param("size", "20")
                        .param("status", "CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderId))
                .andExpect(jsonPath("$.content[0].jobs[0].description").value("Integration repair"));
    }

    @Test
    void approvingEmptyOrderReturnsConflictWithoutChangingRowsOrVersion() throws Exception {
        // Given
        RegisteredCar car = registerCar("WEB00000000000001");
        long orderId = createOrder(car.vin());
        mockMvc.perform(post("/api/orders/{orderId}/diagnose", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DIAGNOSED"));
        OrderSnapshot before = orderSnapshot(orderId);

        // When
        mockMvc.perform(post("/api/orders/{orderId}/approve", orderId))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("An order must contain at least one job before approval"));

        // Then
        assertEquals(before, orderSnapshot(orderId));
    }

    @Test
    void rejectedBatchWithInvalidThirdJobLeavesOrderAndTablesUnchanged() throws Exception {
        // Given
        RegisteredCar car = registerCar("WEB00000000000001");
        long orderId = createOrder(car.vin());
        OrderSnapshot before = orderSnapshot(orderId);

        // When
        mockMvc.perform(post("/api/orders/{orderId}/jobs/batch", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobs":[
                                  {"description":"First valid","laborCost":10.00,"partsCost":5.00},
                                  {"description":"Second valid","laborCost":20.00,"partsCost":10.00},
                                  {"description":"Invalid third","laborCost":-1.00,"partsCost":5.00}
                                ]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[0].field").exists());

        // Then
        assertEquals(before, orderSnapshot(orderId));
    }

    @Test
    void databaseUniqueVinViolationReturnsSanitizedConflict() throws Exception {
        // Given
        RegisteredCar car = registerCar("WEB00000000000001");
        long orderId = createOrder(car.vin());
        OrderSnapshot before = orderSnapshot(orderId);
        doReturn(false).when(carManager).existsByVin(car.vin());

        // When
        mockMvc.perform(post("/api/cars")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"WEB00000000000001","brand":"Other","model":"Vehicle","year":2022,"ownerId":%d}
                                """.formatted(car.clientId())))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value(
                        "A car with VIN 'WEB00000000000001' is already registered"
                ))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("INSERT INTO")
                )))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("cars_vin_key")
                )));

        // Then
        assertEquals(before, orderSnapshot(orderId));
    }

    @Test
    void concurrentUpdateExceptionIsExposedByOrderApiAsConflict() throws Exception {
        // Given
        RegisteredCar car = registerCar("WEB00000000000001");
        long orderId = createOrder(car.vin());
        OrderSnapshot before = orderSnapshot(orderId);
        doThrow(new ConcurrentOrderUpdateException(
                orderId,
                new ObjectOptimisticLockingFailureException(RepairOrder.class, orderId)
        )).when(repairOrderManager).saveAndFlush(any(RepairOrder.class));

        // When
        mockMvc.perform(post("/api/orders/{orderId}/diagnose", orderId))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value(
                        "The order changed while this request was being processed. Retry the request."
                ));

        // Then
        assertEquals(before, orderSnapshot(orderId));
    }

    private RegisteredCar registerCar(String vin) throws Exception {
        MvcResult clientResponse = mockMvc.perform(post("/api/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Integration Client","phone":"+380501234567","email":"web@example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        long clientId = idFromLocation(clientResponse);

        MvcResult carResponse = mockMvc.perform(post("/api/cars")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"%s","brand":"Test","model":"Vehicle","year":2022,"ownerId":%d}
                                """.formatted(vin, clientId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        return new RegisteredCar(vin, clientId, idFromLocation(carResponse));
    }

    private long createOrder(String vin) throws Exception {
        MvcResult response = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"%s","priority":"NORMAL"}
                                """.formatted(vin)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        return idFromLocation(response);
    }

    private static long idFromLocation(MvcResult response) {
        String path = URI.create(response.getResponse().getHeader("Location")).getPath();
        return Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
    }

    private int count(String sql, Object... parameters) {
        return jdbcTemplate.queryForObject(sql, Integer.class, parameters);
    }

    private TableCounts tableCounts() {
        return new TableCounts(
                count("SELECT COUNT(*) FROM clients"),
                count("SELECT COUNT(*) FROM cars"),
                count("SELECT COUNT(*) FROM mechanics"),
                count("SELECT COUNT(*) FROM repair_orders"),
                count("SELECT COUNT(*) FROM repair_jobs")
        );
    }

    private OrderSnapshot orderSnapshot(long orderId) {
        TableCounts counts = tableCounts();
        return jdbcTemplate.queryForObject("""
                SELECT status,
                       version,
                       final_price,
                       completed_at IS NOT NULL AS "completedAtPresent",
                       (SELECT COUNT(*) FROM repair_jobs WHERE repair_order_id = ?) AS "jobCount"
                FROM repair_orders
                WHERE id = ?
                """, (resultSet, rowNumber) -> new OrderSnapshot(
                counts,
                resultSet.getString("status"),
                resultSet.getLong("version"),
                resultSet.getBigDecimal("final_price"),
                resultSet.getBoolean("completedAtPresent"),
                resultSet.getInt("jobCount")
        ), orderId, orderId);
    }

    private record RegisteredCar(String vin, long clientId, long carId) {
    }

    private record TableCounts(int clients, int cars, int mechanics, int orders, int jobs) {
    }

    private record OrderSnapshot(
            TableCounts counts,
            String status,
            long version,
            BigDecimal finalPrice,
            boolean completedAtPresent,
            int jobCount
    ) {
    }
}

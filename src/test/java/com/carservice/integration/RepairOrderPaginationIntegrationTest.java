package com.carservice.integration;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.repository.CarRepository;
import com.carservice.repository.ClientRepository;
import com.carservice.repository.RepairOrderRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class RepairOrderPaginationIntegrationTest extends AbstractIsolatedDatabaseTest {
    private static final int ORDER_COUNT = 55;
    private static final Instant FIRST_CREATED_AT = Instant.parse("2025-01-01T00:00:00Z");

    private final MockMvc mockMvc;
    private final ClientRepository clientRepository;
    private final CarRepository carRepository;
    private final RepairOrderRepository orderRepository;
    private final EntityManagerFactory entityManagerFactory;

    private List<Long> orderIds;

    @Autowired
    RepairOrderPaginationIntegrationTest(
            MockMvc mockMvc,
            ClientRepository clientRepository,
            CarRepository carRepository,
            RepairOrderRepository orderRepository,
            EntityManagerFactory entityManagerFactory
    ) {
        this.mockMvc = mockMvc;
        this.clientRepository = clientRepository;
        this.carRepository = carRepository;
        this.orderRepository = orderRepository;
        this.entityManagerFactory = entityManagerFactory;
    }

    @BeforeEach
    void createOrders() {
        Client client = clientRepository.save(new Client("Pagination Client", "+380501234567", "page@example.com"));
        Car car = carRepository.save(new Car(
                "PAGINATIONVIN0001",
                "Test",
                "Model",
                2022,
                client
        ));

        orderIds = IntStream.range(0, ORDER_COUNT)
                .mapToObj(index -> {
                    RepairOrder order = new RepairOrder(
                            car,
                            OrderPriority.NORMAL,
                            FIRST_CREATED_AT.plusSeconds(index)
                    );
                    if (index % 2 == 0) {
                        order.diagnose();
                    }
                    return orderRepository.save(order);
                })
                .map(RepairOrder::getId)
                .toList();
    }

    @Test
    void defaultPageAndSizeLimitReturnPageResponseAndClampOversizedRequests() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(ORDER_COUNT))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(20))
                .andExpect(jsonPath("$.content[0].id").value(orderIds.getLast()));

        mockMvc.perform(get("/api/orders").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(ORDER_COUNT))
                .andExpect(jsonPath("$.totalPages").value(ORDER_COUNT))
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/orders").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(ORDER_COUNT))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(50));

        mockMvc.perform(get("/api/orders").param("size", "51"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(ORDER_COUNT))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(50));
    }

    @Test
    void pageBeyondLastHasEmptyContentAndKeepsTotalMetadata() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .param("page", "3")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(ORDER_COUNT))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void supportsAscendingAndDescendingSortDirections() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .param("size", "1")
                        .param("sort", "createdAt,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderIds.getFirst()));

        mockMvc.perform(get("/api/orders")
                        .param("size", "1")
                        .param("sort", "createdAt,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderIds.getLast()));
    }

    @Test
    void statusFilterAppliesBeforePaging() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .param("status", OrderStatus.DIAGNOSED.name())
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "id,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].status").value("DIAGNOSED"))
                .andExpect(jsonPath("$.content[0].id").value(orderIds.get(4)))
                .andExpect(jsonPath("$.content[1].id").value(orderIds.get(6)))
                .andExpect(jsonPath("$.totalElements").value(28))
                .andExpect(jsonPath("$.totalPages").value(14));
    }

    @Test
    void sqlStatementCountDoesNotGrowWithRequestedPageSize() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        statistics.clear();
        mockMvc.perform(get("/api/orders").param("size", "1"))
                .andExpect(status().isOk());
        long oneOrderPageStatements = statistics.getPrepareStatementCount();

        statistics.clear();
        mockMvc.perform(get("/api/orders").param("size", "50"))
                .andExpect(status().isOk());
        long fiftyOrderPageStatements = statistics.getPrepareStatementCount();

        assertTrue(oneOrderPageStatements > 0);
        assertEquals(oneOrderPageStatements, fiftyOrderPageStatements);
        assertEquals(3, fiftyOrderPageStatements);
    }
}

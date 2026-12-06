package com.carservice.e2e;

import com.carservice.integration.AbstractDatabaseTest;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.Random.class)
@Tag("e2e")
class CarServiceE2ETest extends AbstractDatabaseTest {
    private static final ApiClient.JobInput NORMAL_JOB =
            new ApiClient.JobInput("Diagnostics", "100.00", "50.00");
    private static final List<ApiClient.JobInput> NORMAL_BATCH = List.of(
            new ApiClient.JobInput("Oil service", "40.00", "20.00"),
            new ApiClient.JobInput("Brake inspection", "60.00", "30.00")
    );

    @LocalServerPort
    private int port;

    @Test
    void fullLifecycleCalculatesNormalAndUrgentCorporatePrices() {
        // Given
        ApiClient api = new ApiClient(port);
        long clientId = api.createClient(true);
        ApiClient.Car car = api.createCar(clientId);
        long mechanicId = api.createMechanic();

        // When
        long normalOrderId = api.createOrder(car.vin(), "NORMAL");
        long normalJobId = api.addJob(normalOrderId, NORMAL_JOB);
        List<Long> normalBatchJobIds = api.addJobs(normalOrderId, NORMAL_BATCH);
        completeLifecycle(api, normalOrderId, mechanicId,
                Stream.concat(Stream.of(normalJobId), normalBatchJobIds.stream()).toList());

        long urgentOrderId = api.createOrder(car.vin(), "URGENT");
        long urgentJobId = api.addJob(urgentOrderId,
                new ApiClient.JobInput("Urgent repair", "100.00", "100.00"));
        completeLifecycle(api, urgentOrderId, mechanicId, List.of(urgentJobId));

        // Then
        ApiClient.ApiResponse normalOrder = api.get("/api/orders/" + normalOrderId);
        api.assertStatus(normalOrder, 200);
        assertEquals("COMPLETED", api.at(normalOrder, "/status").asText());
        assertNotNull(api.at(normalOrder, "/completedAt").asText(null));
        assertEquals(260.00, api.at(normalOrder, "/finalPrice").asDouble(), 0.001);
        ApiClient.ApiResponse normalPrice = api.get("/api/orders/" + normalOrderId + "/price");
        api.assertStatus(normalPrice, 200);
        assertEquals(260.00, api.at(normalPrice, "/finalPrice").asDouble(), 0.001);

        ApiClient.ApiResponse urgentOrder = api.get("/api/orders/" + urgentOrderId);
        api.assertStatus(urgentOrder, 200);
        assertEquals("COMPLETED", api.at(urgentOrder, "/status").asText());
        assertNotNull(api.at(urgentOrder, "/completedAt").asText(null));
        assertEquals(192.00, api.at(urgentOrder, "/finalPrice").asDouble(), 0.001);
        ApiClient.ApiResponse urgentPrice = api.get("/api/orders/" + urgentOrderId + "/price");
        api.assertStatus(urgentPrice, 200);
        assertEquals(192.00, api.at(urgentPrice, "/finalPrice").asDouble(), 0.001);
    }

    @Test
    void busyMechanicConflictLeavesBothOrdersUnchanged() {
        // Given
        ApiClient api = new ApiClient(port);
        ApiClient.Car car = api.createCar(api.createClient(false));
        long mechanicId = api.createMechanic();
        long orderA = api.createOrder(car.vin(), "NORMAL");
        long orderB = api.createOrder(car.vin(), "NORMAL");
        api.addJob(orderA, NORMAL_JOB);
        api.addJob(orderB, NORMAL_JOB);
        diagnoseAndApprove(api, orderA);
        api.assertStatus(api.postJson("/api/orders/" + orderA + "/assign-mechanic",
                "{\"mechanicId\":%d}".formatted(mechanicId)), 200);
        api.assertStatus(api.post("/api/orders/" + orderA + "/start"), 200);
        diagnoseAndApprove(api, orderB);

        // When
        ApiClient.ApiResponse conflict = api.postJson("/api/orders/" + orderB + "/assign-mechanic",
                "{\"mechanicId\":%d}".formatted(mechanicId));

        // Then
        assertProblem(api, conflict, 409);
        assertEquals("IN_PROGRESS", api.at(order(api, orderA), "/status").asText());
        assertEquals("APPROVED", api.at(order(api, orderB), "/status").asText());
    }

    @Test
    void rejectedRequestsReturnSanitizedProblemsAndDoNotApplyChanges() {
        // Given
        ApiClient api = new ApiClient(port);
        ApiClient.Car car = api.createCar(api.createClient(false));
        long mechanicId = api.createMechanic();

        long emptyOrderId = api.createOrder(car.vin(), "NORMAL");
        api.assertStatus(api.post("/api/orders/" + emptyOrderId + "/diagnose"), 200);

        long unassignedOrderId = api.createOrder(car.vin(), "NORMAL");
        api.addJob(unassignedOrderId, NORMAL_JOB);
        diagnoseAndApprove(api, unassignedOrderId);

        long completedOrderId = api.createOrder(car.vin(), "NORMAL");
        long completedJobId = api.addJob(completedOrderId, NORMAL_JOB);
        completeLifecycle(api, completedOrderId, mechanicId, List.of(completedJobId));

        long createdOrderId = api.createOrder(car.vin(), "NORMAL");
        long invalidBatchOrderId = api.createOrder(car.vin(), "NORMAL");

        // When
        ApiClient.ApiResponse emptyApproval = api.post("/api/orders/" + emptyOrderId + "/approve");
        ApiClient.ApiResponse missingMechanicStart = api.post("/api/orders/" + unassignedOrderId + "/start");
        ApiClient.ApiResponse completedModification = api.postJson(
                "/api/orders/" + completedOrderId + "/jobs", NORMAL_JOB.toJson()
        );
        ApiClient.ApiResponse forbiddenTransition = api.post("/api/orders/" + createdOrderId + "/complete");
        ApiClient.ApiResponse duplicateVin = api.postJson("/api/cars", """
                {"vin":"%s","brand":"Honda","model":"Civic","year":2023,"ownerId":%d}
                """.formatted(car.vin(), api.createClient(false)));
        ApiClient.ApiResponse invalidBody = api.postJson("/api/clients",
                "{\"name\":\"\",\"phone\":\"bad\",\"email\":\"bad\"}");
        ApiClient.ApiResponse unknownId = api.get("/api/orders/9223372036854775807");
        ApiClient.ApiResponse invalidBatch = api.postJson("/api/orders/" + invalidBatchOrderId + "/jobs/batch", """
                {"jobs":[
                  {"description":"Valid job","laborCost":10.00,"partsCost":5.00},
                  {"description":"Invalid job","laborCost":-1.00,"partsCost":0.00}
                ]}
                """);

        // Then
        Stream.of(emptyApproval, missingMechanicStart, completedModification, forbiddenTransition,
                        duplicateVin)
                .forEach(response -> assertProblem(api, response, 409));
        Stream.of(invalidBody, invalidBatch).forEach(response -> {
            assertProblem(api, response, 400);
            assertFalse(api.at(response, "/errors").isEmpty());
        });
        assertProblem(api, unknownId, 404);
        assertEquals("DIAGNOSED", api.at(order(api, emptyOrderId), "/status").asText());
        assertEquals("APPROVED", api.at(order(api, unassignedOrderId), "/status").asText());
        assertEquals("COMPLETED", api.at(order(api, completedOrderId), "/status").asText());
        ApiClient.ApiResponse jobs = api.get("/api/orders/" + invalidBatchOrderId + "/jobs");
        api.assertStatus(jobs, 200);
        assertTrue(api.at(jobs, "").isEmpty());
    }

    @Test
    void paginationSortsAndAppliesSizeLimitUsingOnlyThisTestsOrders() {
        // Given
        ApiClient api = new ApiClient(port);
        ApiClient.Car car = api.createCar(api.createClient(false));
        List<Long> createdOrderIds = IntStream.range(0, 55)
                .mapToObj(index -> api.createOrder(car.vin(), "NORMAL"))
                .toList();

        // When
        ApiClient.ApiResponse firstPage = api.orders(0, 50, "id,asc");
        api.assertStatus(firstPage, 200);
        assertEquals(50, api.at(firstPage, "/content").size());
        int totalPages = api.at(firstPage, "/totalPages").asInt();
        List<Long> allOrderIds = Stream.concat(
                        Stream.of(firstPage),
                        IntStream.range(1, totalPages)
                                .mapToObj(page -> api.orders(page, 50, "id,asc"))
                )
                .flatMap(response -> api.longList(response, "/content").stream())
                .toList();
        List<Long> ownOrderIdsInResponse = allOrderIds.stream()
                .filter(createdOrderIds::contains)
                .toList();
        ApiClient.ApiResponse firstDescendingPage = api.orders(0, 50, "id,desc");
        api.assertStatus(firstDescendingPage, 200);
        int descendingTotalPages = api.at(firstDescendingPage, "/totalPages").asInt();
        List<Long> descendingOrderIds = Stream.concat(
                        Stream.of(firstDescendingPage),
                        IntStream.range(1, descendingTotalPages)
                                .mapToObj(page -> api.orders(page, 50, "id,desc"))
                )
                .flatMap(response -> api.longList(response, "/content").stream())
                .toList();
        List<Long> ownOrderIdsInDescendingResponse = descendingOrderIds.stream()
                .filter(createdOrderIds::contains)
                .toList();

        // Then
        assertEquals(createdOrderIds.stream().sorted().toList(), ownOrderIdsInResponse);
        assertEquals(createdOrderIds.stream().sorted(java.util.Comparator.reverseOrder()).toList(),
                ownOrderIdsInDescendingResponse);
        ApiClient.ApiResponse cappedPage = api.orders(0, 51, "id,asc");
        api.assertStatus(cappedPage, 200);
        assertEquals(50, api.at(cappedPage, "/content").size());
        assertEquals(api.at(firstPage, "/totalElements").asLong(),
                api.at(cappedPage, "/totalElements").asLong());
        ApiClient.ApiResponse pastLastPage = api.orders(api.at(cappedPage, "/totalPages").asInt(), 50, "id,asc");
        api.assertStatus(pastLastPage, 200);
        assertTrue(api.at(pastLastPage, "/content").isEmpty());
        assertEquals(api.at(cappedPage, "/totalElements").asLong(),
                api.at(pastLastPage, "/totalElements").asLong());

        int firstCreatedOrderIndex = allOrderIds.indexOf(createdOrderIds.getFirst());
        int boundaryPageNumber = firstCreatedOrderIndex / 2;
        ApiClient.ApiResponse boundaryPage = api.orders(boundaryPageNumber, 2, "id,asc");
        api.assertStatus(boundaryPage, 200);
        List<Long> boundaryIds = api.longList(boundaryPage, "/content");
        assertEquals(createdOrderIds.getFirst(), boundaryIds.get(firstCreatedOrderIndex % 2));
        assertEquals(Set.copyOf(allOrderIds.subList(boundaryPageNumber * 2,
                        Math.min(boundaryPageNumber * 2 + 2, allOrderIds.size()))),
                Set.copyOf(boundaryIds));
    }

    private static void completeLifecycle(
            ApiClient api,
            long orderId,
            long mechanicId,
            List<Long> jobIds
    ) {
        diagnoseAndApprove(api, orderId);
        api.assertStatus(api.postJson("/api/orders/" + orderId + "/assign-mechanic",
                "{\"mechanicId\":%d}".formatted(mechanicId)), 200);
        api.assertStatus(api.post("/api/orders/" + orderId + "/start"), 200);
        jobIds.stream().forEach(jobId ->
                api.assertStatus(api.post("/api/orders/" + orderId + "/jobs/" + jobId + "/complete"), 200)
        );
        api.assertStatus(api.post("/api/orders/" + orderId + "/complete"), 200);
    }

    private static void diagnoseAndApprove(ApiClient api, long orderId) {
        api.assertStatus(api.post("/api/orders/" + orderId + "/diagnose"), 200);
        api.assertStatus(api.post("/api/orders/" + orderId + "/approve"), 200);
    }

    private static ApiClient.ApiResponse order(ApiClient api, long orderId) {
        ApiClient.ApiResponse response = api.get("/api/orders/" + orderId);
        api.assertStatus(response, 200);
        return response;
    }

    private static void assertProblem(ApiClient api, ApiClient.ApiResponse response, int status) {
        api.assertStatus(response, status);
        assertTrue(response.contentType().startsWith("application/problem+json"));
        assertEquals(status, api.at(response, "/status").asInt());
        assertNotNull(api.at(response, "/title").asText(null));
        assertNotNull(api.at(response, "/detail").asText(null));
        String body = response.body().toLowerCase(Locale.ROOT);
        assertFalse(body.contains("exception"));
        assertFalse(body.contains("select "));
        assertFalse(body.contains("insert into"));
        assertFalse(body.contains("org.springframework"));
    }
}

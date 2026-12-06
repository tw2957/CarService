package com.carservice.e2e;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ApiClient {
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final RestTestClient client;

    ApiClient(int port) {
        this.client = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    long createClient(boolean corporate) {
        String unique = UUID.randomUUID().toString();
        String body = corporate
                ? """
                {"name":"E2E Client %s","phone":"%s","email":"e2e-%s@example.test",
                 "companyName":"E2E Fleet %s","partsDiscountPercent":10,"laborDiscountPercent":15}
                """.formatted(unique, phoneNumber(), unique, unique)
                : """
                {"name":"E2E Client %s","phone":"%s","email":"e2e-%s@example.test"}
                """.formatted(unique, phoneNumber(), unique);
        return created(postJson("/api/clients", body));
    }

    Car createCar(long ownerId) {
        String vin = "E2" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 15).toUpperCase();
        String body = """
                {"vin":"%s","brand":"Toyota","model":"Corolla","year":2024,"ownerId":%d}
                """.formatted(vin, ownerId);
        return new Car(created(postJson("/api/cars", body)), vin);
    }

    long createMechanic() {
        String unique = UUID.randomUUID().toString();
        return created(postJson("/api/mechanics", """
                {"name":"E2E Mechanic %s","specialization":"General repair"}
                """.formatted(unique)));
    }

    long createOrder(String vin, String priority) {
        ApiResponse response = postJson("/api/orders", """
                {"vin":"%s","priority":"%s"}
                """.formatted(vin, priority));
        long id = created(response);
        assertTrue(response.location().endsWith("/" + id));
        return id;
    }

    long addJob(long orderId, JobInput job) {
        return created(postJson("/api/orders/" + orderId + "/jobs", job.toJson()));
    }

    List<Long> addJobs(long orderId, List<JobInput> jobs) {
        String jobsJson = jobs.stream()
                .map(JobInput::toJson)
                .collect(Collectors.joining(","));
        ApiResponse response = postJson(
                "/api/orders/" + orderId + "/jobs/batch",
                "{\"jobs\":[" + jobsJson + "]}"
        );
        assertStatus(response, 201);
        return longList(response, "");
    }

    ApiResponse post(String path) {
        return exchange(client.post().uri(path).accept(MediaType.APPLICATION_JSON).exchange());
    }

    ApiResponse postJson(String path, String body) {
        return exchange(client.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange());
    }

    ApiResponse get(String path) {
        return exchange(client.get().uri(path).accept(MediaType.APPLICATION_JSON).exchange());
    }

    ApiResponse orders(int page, int size, String sort) {
        String uri = "/api/orders?page=%d&size=%d&sort=%s".formatted(page, size, sort);
        return get(uri);
    }

    void assertStatus(ApiResponse response, int status) {
        assertEquals(status, response.statusCode(), response.body());
    }

    JsonNode json(ApiResponse response) {
        return JSON_MAPPER.readTree(response.body());
    }

    JsonNode at(ApiResponse response, String pointer) {
        return json(response).at(pointer);
    }

    List<Long> longList(ApiResponse response, String pointer) {
        return StreamSupport.stream(at(response, pointer).spliterator(), false)
                .map(node -> node.isNumber() ? node.asLong() : node.path("id").asLong())
                .toList();
    }

    private long created(ApiResponse response) {
        assertStatus(response, 201);
        return json(response).path("id").asLong();
    }

    private ApiResponse exchange(RestTestClient.ResponseSpec responseSpec) {
        EntityExchangeResult<String> result = responseSpec.expectBody(String.class).returnResult();
        return new ApiResponse(
                result.getStatus().value(),
                result.getResponseHeaders().getFirst(HttpHeaders.CONTENT_TYPE),
                result.getResponseHeaders().getFirst(HttpHeaders.LOCATION),
                result.getResponseBody()
        );
    }

    private String phoneNumber() {
        long suffix = Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 1_000_000_000L);
        return "+38050%09d".formatted(suffix);
    }

    record Car(long id, String vin) {
    }

    record ApiResponse(int statusCode, String contentType, String location, String body) {
    }

    record JobInput(String description, String laborCost, String partsCost) {
        String toJson() {
            return """
                    {"description":"%s","laborCost":%s,"partsCost":%s}
                    """.formatted(description, laborCost, partsCost);
        }
    }
}

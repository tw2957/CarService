package com.carservice.unit;

import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.ClientNotFoundException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;
import com.carservice.service.CarService;
import com.carservice.service.RepairOrderService;
import com.carservice.web.controller.CarController;
import com.carservice.web.controller.ClientController;
import com.carservice.web.controller.MechanicController;
import com.carservice.web.controller.RepairOrderController;
import com.carservice.web.error.GlobalExceptionHandler;
import com.carservice.web.mapper.CarServiceWebMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        ClientController.class,
        CarController.class,
        MechanicController.class,
        RepairOrderController.class
})
@Import({CarServiceWebMapper.class, GlobalExceptionHandler.class})
@Tag("unit")
class RestControllerWebMvcTest {
    private final MockMvc mockMvc;

    @MockitoBean
    private CarService carService;

    @MockitoBean
    private RepairOrderService repairOrderService;

    @Autowired
    RestControllerWebMvcTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    private Client client;
    private Car car;
    private Mechanic mechanic;
    private RepairOrder order;
    private RepairJob job;

    @BeforeEach
    void setUp() {
        client = TestFixtures.client();
        TestFixtures.withId(client, 10L);
        car = TestFixtures.car(client);
        TestFixtures.withId(car, 20L);
        mechanic = TestFixtures.mechanic();
        TestFixtures.withId(mechanic, 30L);
        order = new RepairOrder(car, OrderPriority.NORMAL, Instant.parse("2025-01-02T03:04:05Z"));
        TestFixtures.withId(order, 40L);
        job = TestFixtures.job(new BigDecimal("15.00"), new BigDecimal("25.00"));
        TestFixtures.withId(job, 50L);
        order.addJob(job);
        order.assignMechanic(mechanic, false);
    }

    @Test
    void clientCreateAndGetReturnExpectedStatusLocationAndJson() throws Exception {
        // Given
        when(carService.registerClient(any(Client.class))).thenReturn(client);
        when(carService.getClient(10L)).thenReturn(client);

        // When
        var createResponse = mockMvc.perform(post("/api/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test Client","phone":"+380501234567","email":"test@example.com"}
                                """));

        // Then
        createResponse
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/clients/10")))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Test Client"))
                .andExpect(jsonPath("$.companyName").doesNotExist());

        // When
        var getResponse = mockMvc.perform(get("/api/clients/10"));

        // Then
        getResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void carCreateLoadsOwnerAndGetReturnsExpectedJson() throws Exception {
        // Given
        when(carService.getClient(10L)).thenReturn(client);
        when(carService.registerCar(any(Car.class))).thenReturn(car);
        when(carService.getCar(20L)).thenReturn(car);

        // When
        var createResponse = mockMvc.perform(post("/api/cars")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"TESTVIN000000001","brand":"Test","model":"Model","year":2020,"ownerId":10}
                                """));

        // Then
        createResponse
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/cars/20")))
                .andExpect(jsonPath("$.vin").value(car.getVin()))
                .andExpect(jsonPath("$.ownerId").value(10));
        verify(carService).getClient(10L);

        // When
        var getResponse = mockMvc.perform(get("/api/cars/20"));

        // Then
        getResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(10));
    }

    @Test
    void mechanicCreateAndGetReturnExpectedStatusLocationAndJson() throws Exception {
        // Given
        when(carService.registerMechanic(any(Mechanic.class))).thenReturn(mechanic);
        when(carService.getMechanic(30L)).thenReturn(mechanic);

        // When
        var createResponse = mockMvc.perform(post("/api/mechanics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test Mechanic","specialization":"General"}
                                """));

        // Then
        createResponse
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/mechanics/30")))
                .andExpect(jsonPath("$.specialization").value("General"));

        // When
        var getResponse = mockMvc.perform(get("/api/mechanics/30"));

        // Then
        getResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Mechanic"));
    }

    @Test
    void orderCreateGetListAndPriceReturnExpectedJson() throws Exception {
        // Given
        when(repairOrderService.createOrder("TESTVIN000000001", OrderPriority.NORMAL)).thenReturn(order);
        when(repairOrderService.getOrder(40L)).thenReturn(order);
        when(repairOrderService.getOrders(any(Pageable.class), isNull()))
                .thenAnswer(invocation -> pageWithOrder(invocation.getArgument(0)));
        when(repairOrderService.getOrders(any(Pageable.class), eq(OrderStatus.CREATED)))
                .thenAnswer(invocation -> pageWithOrder(invocation.getArgument(0)));
        when(repairOrderService.calculateBasePrice(40L)).thenReturn(new BigDecimal("40.00"));
        when(repairOrderService.calculateFinalPrice(40L)).thenReturn(new BigDecimal("45.00"));

        // When
        var createResponse = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"TESTVIN000000001","priority":"NORMAL"}
                                """));

        // Then
        createResponse
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/orders/40")))
                .andExpect(jsonPath("$.carVin").value("TESTVIN000000001"))
                .andExpect(jsonPath("$.jobs[0].id").value(50));

        // When
        var getResponse = mockMvc.perform(get("/api/orders/40"));

        // Then
        getResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mechanicName").value("Test Mechanic"));

        // When
        var listResponse = mockMvc.perform(get("/api/orders"));

        // Then
        listResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(40))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        // When
        var filteredResponse = mockMvc.perform(get("/api/orders").param("status", "CREATED"));

        // Then
        filteredResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("CREATED"));

        // When
        var priceResponse = mockMvc.perform(get("/api/orders/40/price"));

        // Then
        priceResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value(40.0))
                .andExpect(jsonPath("$.finalPrice").value(45.0));
    }

    @ParameterizedTest
    @MethodSource("invalidOrderPageParameters")
    void invalidOrderPageParametersReturnProblemDetails(String parameter, String value) throws Exception {
        // Given
        var request = get("/api/orders").param(parameter, value);

        // When
        var response = mockMvc.perform(request);

        // Then
        response
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void acceptsAllowedSortAndAppendsStableIdOrdering() throws Exception {
        when(repairOrderService.getOrders(any(Pageable.class), isNull()))
                .thenAnswer(invocation -> pageWithOrder(invocation.getArgument(0)));

        mockMvc.perform(get("/api/orders").param("sort", "createdAt,asc"))
                .andExpect(status().isOk());

        verify(repairOrderService).getOrders(argThat(pageable -> {
            Sort.Order createdAtOrder = pageable.getSort().getOrderFor("createdAt");
            Sort.Order idOrder = pageable.getSort().getOrderFor("id");
            return createdAtOrder != null
                    && createdAtOrder.isAscending()
                    && idOrder != null
                    && idOrder.isDescending();
        }), isNull());
    }

    @Test
    void jobsCanBeReadCreatedInBatchAndCompleted() throws Exception {
        when(repairOrderService.getJobs(40L)).thenReturn(List.of(job));
        when(repairOrderService.getJob(40L, 50L)).thenReturn(job);
        RepairJob persistedSingleJob = TestFixtures.job(new BigDecimal("20.00"), new BigDecimal("30.00"));
        TestFixtures.withId(persistedSingleJob, 51L);
        when(repairOrderService.addJob(eq(40L), any(RepairJob.class))).thenAnswer(invocation -> {
            order.addJob(persistedSingleJob);
            return persistedSingleJob;
        });

        mockMvc.perform(get("/api/orders/40/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(50));
        mockMvc.perform(get("/api/orders/40/jobs/50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Test repair job"));
        mockMvc.perform(post("/api/orders/40/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"New repair job","laborCost":30.00,"partsCost":20.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/orders/40/jobs/51")))
                .andExpect(jsonPath("$.id").value(51));

        RepairJob firstNewJob = TestFixtures.job(new BigDecimal("20.00"), new BigDecimal("30.00"));
        RepairJob secondNewJob = TestFixtures.job(new BigDecimal("40.00"), new BigDecimal("50.00"));
        TestFixtures.withId(firstNewJob, 52L);
        TestFixtures.withId(secondNewJob, 53L);
        order.addJob(firstNewJob);
        order.addJob(secondNewJob);
        when(repairOrderService.addJobs(eq(40L), anyList())).thenReturn(List.of(firstNewJob, secondNewJob));

        mockMvc.perform(post("/api/orders/40/jobs/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobs":[
                                  {"description":"Batch one","laborCost":30.00,"partsCost":20.00},
                                  {"description":"Batch two","laborCost":50.00,"partsCost":40.00}
                                ]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].id").value(52))
                .andExpect(jsonPath("$[1].id").value(53));

        RepairOrder inProgressOrder = createInProgressOrderWithCompletedJob();
        RepairJob completedJob = inProgressOrder.getJobs().get(0);
        when(repairOrderService.completeJob(40L, 50L)).thenReturn(completedJob);
        clearInvocations(repairOrderService);
        mockMvc.perform(post("/api/orders/40/jobs/50/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(50))
                .andExpect(jsonPath("$.completed").value(true));
        verify(repairOrderService).completeJob(40L, 50L);
        verify(repairOrderService, never()).getJob(40L, 50L);
    }

    @Test
    void stateActionsReturnOrderAndCancelReturnsNoContent() throws Exception {
        // Given
        when(repairOrderService.diagnose(40L)).thenReturn(order);
        when(repairOrderService.approve(40L)).thenReturn(order);
        when(repairOrderService.assignMechanic(40L, 30L)).thenReturn(order);
        when(repairOrderService.startProgress(40L)).thenReturn(order);
        when(repairOrderService.complete(40L)).thenReturn(order);
        when(repairOrderService.cancel(40L)).thenReturn(order);

        // When
        var diagnoseResponse = mockMvc.perform(post("/api/orders/40/diagnose"));

        // Then
        diagnoseResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(40));

        // When
        var approveResponse = mockMvc.perform(post("/api/orders/40/approve"));

        // Then
        approveResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"));

        // When
        var assignResponse = mockMvc.perform(post("/api/orders/40/assign-mechanic")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mechanicId":30}
                                """));

        // Then
        assignResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mechanicId").value(30));

        // When
        var startResponse = mockMvc.perform(post("/api/orders/40/start"));

        // Then
        startResponse
                .andExpect(status().isOk());

        // When
        var completeResponse = mockMvc.perform(post("/api/orders/40/complete"));

        // Then
        completeResponse
                .andExpect(status().isOk());

        // When
        var cancelResponse = mockMvc.perform(post("/api/orders/40/cancel"));

        // Then
        cancelResponse
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void invalidRequestBodyReturnsProblemDetailWithFieldErrors() throws Exception {
        // Given
        var request = post("/api/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","phone":"","email":"not-an-email"}
                                """);

        // When
        var response = mockMvc.perform(request);

        // Then
        response
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value("/api/clients"))
                .andExpect(jsonPath("$.errors[0].field").exists())
                .andExpect(jsonPath("$.errors[0].message").exists());
    }

    @Test
    void missingResourcesReturnProblemDetailFromControllers() throws Exception {
        when(carService.getClient(404L)).thenThrow(new ClientNotFoundException(404L));
        when(carService.getCar(404L)).thenThrow(new CarNotFoundException(404L));
        when(carService.getMechanic(404L)).thenThrow(new MechanicNotFoundException(404L));
        when(repairOrderService.getOrder(404L)).thenThrow(new OrderNotFoundException(404L));

        assertNotFound("/api/clients/404");
        assertNotFound("/api/cars/404");
        assertNotFound("/api/mechanics/404");
        assertNotFound("/api/orders/404");
    }

    private void assertNotFound(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value(path));
    }

    private RepairOrder createInProgressOrderWithCompletedJob() {
        RepairOrder inProgress = new RepairOrder(
                car,
                OrderPriority.NORMAL,
                Instant.parse("2025-01-02T03:04:05Z")
        );
        TestFixtures.withId(inProgress, 40L);
        RepairJob completed = TestFixtures.job(new BigDecimal("15.00"), new BigDecimal("25.00"));
        TestFixtures.withId(completed, 50L);
        inProgress.addJob(completed);
        inProgress.diagnose();
        inProgress.approve();
        inProgress.assignMechanic(mechanic, false);
        inProgress.startProgress(false);
        inProgress.completeJob(50L);
        return inProgress;
    }

    private Page<RepairOrder> pageWithOrder(Pageable pageable) {
        return new PageImpl<>(List.of(order), pageable, 1);
    }

    private static Stream<Arguments> invalidOrderPageParameters() {
        return Stream.of(
                Arguments.of("page", "-1"),
                Arguments.of("size", "0"),
                Arguments.of("size", "-1"),
                Arguments.of("sort", "unknown,asc"),
                Arguments.of("sort", "createdAt,side"),
                Arguments.of("sort", "id,asc,createdAt,desc")
        );
    }
}

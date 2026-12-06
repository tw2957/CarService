package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.web.dto.AddJobRequest;
import com.carservice.web.dto.AddJobsRequest;
import com.carservice.web.dto.CarResponse;
import com.carservice.web.dto.ClientResponse;
import com.carservice.web.dto.CreateCarRequest;
import com.carservice.web.dto.CreateClientRequest;
import com.carservice.web.dto.CreateMechanicRequest;
import com.carservice.web.dto.CreateOrderRequest;
import com.carservice.web.dto.JobResponse;
import com.carservice.web.dto.MechanicResponse;
import com.carservice.web.dto.OrderResponse;
import com.carservice.web.dto.PriceResponse;
import com.carservice.web.mapper.CarServiceWebMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("unit")
class CarServiceWebMapperTest {
    private final CarServiceWebMapper mapper = new CarServiceWebMapper();

    @Test
    void mapsRegularAndCorporateClientRequestsAndResponses() {
        Client regular = mapper.toDomain(new CreateClientRequest(
                "Regular Client",
                "+380501234567",
                "regular@example.com",
                null,
                null,
                null
        ));
        CorporateClient corporate = assertInstanceOf(
                CorporateClient.class,
                mapper.toDomain(new CreateClientRequest(
                        "Corporate Contact",
                        "+380671234567",
                        "corporate@example.com",
                        "Example Corp",
                        new BigDecimal("12.5"),
                        new BigDecimal("7")
                ))
        );

        assertEquals("Regular Client", regular.getName());
        ClientResponse regularResponse = mapper.toResponse(regular);
        assertNull(regularResponse.companyName());
        assertNull(regularResponse.laborDiscountPercent());
        assertNull(regularResponse.partsDiscountPercent());

        assertEquals("Example Corp", corporate.getCompanyName());
        assertEquals(new BigDecimal("12.50"), corporate.getDiscount().getLaborPercent());
        assertEquals(new BigDecimal("7.00"), corporate.getDiscount().getPartsPercent());
        ClientResponse corporateResponse = mapper.toResponse(corporate);
        assertEquals("Example Corp", corporateResponse.companyName());
        assertEquals(new BigDecimal("12.50"), corporateResponse.laborDiscountPercent());
        assertEquals(new BigDecimal("7.00"), corporateResponse.partsDiscountPercent());
    }

    @Test
    void mapsCarAndMechanicRequestsAndResponses() {
        Client owner = TestFixtures.client();
        TestFixtures.withId(owner, 5L);
        Car car = mapper.toDomain(new CreateCarRequest(
                " testvin ",
                "Test",
                "Model",
                2020,
                5L
        ), owner);
        TestFixtures.withId(car, 6L);
        Mechanic mechanic = mapper.toDomain(new CreateMechanicRequest("Test Mechanic", "General"));
        TestFixtures.withId(mechanic, 7L);

        CarResponse carResponse = mapper.toResponse(car);
        MechanicResponse mechanicResponse = mapper.toResponse(mechanic);

        assertEquals("TESTVIN", car.getVin());
        assertEquals(5L, carResponse.ownerId());
        assertEquals("TESTVIN", carResponse.vin());
        assertEquals(7L, mechanicResponse.id());
        assertEquals("General", mechanicResponse.specialization());
    }

    @Test
    void mapsOrderAndJobRequestsAndOrderResponse() {
        Client owner = TestFixtures.client();
        Car car = TestFixtures.car(owner);
        Instant createdAt = Instant.parse("2025-01-02T03:04:05Z");
        RepairOrder order = mapper.toDomain(
                new CreateOrderRequest(car.getVin(), OrderPriority.URGENT),
                car,
                createdAt
        );
        TestFixtures.withId(order, 10L);
        List<RepairJob> jobs = mapper.toDomain(new AddJobsRequest(List.of(
                new AddJobRequest("First job", new BigDecimal("12.345"), new BigDecimal("1"))
        )));
        RepairJob job = jobs.get(0);
        TestFixtures.withId(job, 11L);
        order.addJob(job);
        Mechanic mechanic = TestFixtures.mechanic();
        TestFixtures.withId(mechanic, 12L);
        order.assignMechanic(mechanic, false);

        OrderResponse response = mapper.toResponse(order);
        JobResponse jobResponse = mapper.toResponse(job);

        assertEquals(10L, response.id());
        assertEquals(car.getVin(), response.carVin());
        assertEquals(OrderPriority.URGENT, response.priority());
        assertEquals(12L, response.mechanicId());
        assertEquals("Test Mechanic", response.mechanicName());
        assertEquals(createdAt, response.createdAt());
        assertEquals(1, response.jobs().size());
        assertEquals(new BigDecimal("12.35"), jobResponse.laborCost());
        assertEquals(new BigDecimal("1.00"), jobResponse.partsCost());
        assertEquals(11L, response.jobs().get(0).id());
    }

    @Test
    void mapsOrdersWithoutMechanicAndMoneyResponsesWithScaleTwo() {
        Client owner = TestFixtures.client();
        RepairOrder order = new RepairOrder(
                TestFixtures.car(owner),
                OrderPriority.NORMAL,
                Instant.parse("2025-01-02T03:04:05Z")
        );

        OrderResponse response = mapper.toResponse(order);
        PriceResponse priceResponse = mapper.toResponse(
                new BigDecimal("10.005"),
                new BigDecimal("4.1")
        );

        assertNull(response.mechanicId());
        assertNull(response.mechanicName());
        assertEquals(new BigDecimal("10.01"), priceResponse.basePrice());
        assertEquals(new BigDecimal("4.10"), priceResponse.finalPrice());
    }

}

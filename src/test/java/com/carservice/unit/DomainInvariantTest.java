package com.carservice.unit;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.exception.RepairJobNotFoundException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import com.carservice.service.CarService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.function.Executable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Year;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class DomainInvariantTest {

    @ParameterizedTest
    @MethodSource("invalidDomainInputs")
    void domainRejectsInvalidRequestEquivalentValues(
            String invalidValue,
            Executable domainOperation,
            String expectedMessage
    ) {
        // Given
        // Each case supplies an invalid value used by a corresponding request DTO.

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                domainOperation
        );

        // Then
        assertTrue(
                exception.getMessage().contains(expectedMessage),
                () -> invalidValue + " should fail with a domain message containing " + expectedMessage
        );
    }

    private static Stream<Arguments> invalidDomainInputs() {
        Instant createdAt = Instant.parse("2025-01-02T03:04:05Z");
        return Stream.of(
                Arguments.of("blank client name", (Executable) () ->
                        new Client("", "+380501234567", "person@example.com"), "Client name"),
                Arguments.of("blank client phone", (Executable) () ->
                        new Client("Person", " ", "person@example.com"), "Client phone"),
                Arguments.of("malformed email", (Executable) () ->
                        new Client("Person", "+380501234567", "invalid-email"), "email"),
                Arguments.of("blank VIN", (Executable) () ->
                        new Car(" ", "Brand", "Model", 2020, TestFixtures.client()), "Car VIN"),
                Arguments.of("blank car brand", (Executable) () ->
                        new Car("TESTVIN", " ", "Model", 2020, TestFixtures.client()), "Car brand"),
                Arguments.of("blank car model", (Executable) () ->
                        new Car("TESTVIN", "Brand", "", 2020, TestFixtures.client()), "Car model"),
                Arguments.of("year below minimum", (Executable) () ->
                        new Car("TESTVIN", "Brand", "Model", 1885, TestFixtures.client()), "Car year"),
                Arguments.of("missing car owner", (Executable) () ->
                        new Car("TESTVIN", "Brand", "Model", 2020, null), "Car owner"),
                Arguments.of("blank mechanic name", (Executable) () ->
                        new Mechanic("", "General"), "Mechanic name"),
                Arguments.of("blank mechanic specialization", (Executable) () ->
                        new Mechanic("Mechanic", " "), "Mechanic specialization"),
                Arguments.of("blank order VIN", (Executable) () ->
                        new Car("", "Brand", "Model", 2020, TestFixtures.client()), "Car VIN"),
                Arguments.of("missing order priority", (Executable) () ->
                        new RepairOrder(
                                TestFixtures.car(TestFixtures.client()),
                                null,
                                createdAt
                        ), "Order priority"),
                Arguments.of("missing order car", (Executable) () ->
                        new RepairOrder(null, OrderPriority.NORMAL, createdAt), "Order car"),
                Arguments.of("blank job description", (Executable) () ->
                        new RepairJob(" ", BigDecimal.ZERO, BigDecimal.ZERO), "Repair job description"),
                Arguments.of("missing labor cost", (Executable) () ->
                        new RepairJob("Job", null, BigDecimal.ZERO), "Labor cost"),
                Arguments.of("negative labor cost", (Executable) () ->
                        new RepairJob("Job", new BigDecimal("-0.01"), BigDecimal.ZERO), "Labor cost"),
                Arguments.of("missing parts cost", (Executable) () ->
                        new RepairJob("Job", BigDecimal.ZERO, null), "Parts cost"),
                Arguments.of("negative parts cost", (Executable) () ->
                        new RepairJob("Job", BigDecimal.ZERO, new BigDecimal("-0.01")), "Parts cost"),
                Arguments.of("blank company name", (Executable) () ->
                        new CorporateClient(
                                "Contact",
                                "+380501234567",
                                "contact@example.com",
                                " ",
                                ClientDiscount.NONE
                        ), "Company name"),
                Arguments.of("missing company name", (Executable) () ->
                        new CorporateClient(
                                "Contact",
                                "+380501234567",
                                "contact@example.com",
                                null,
                                ClientDiscount.NONE
                        ), "Company name"),
                Arguments.of("missing labor discount", (Executable) () ->
                        new ClientDiscount(null, BigDecimal.ZERO), "Labor discount"),
                Arguments.of("negative parts discount", (Executable) () ->
                        new ClientDiscount(BigDecimal.ZERO, new BigDecimal("-0.01")), "Parts discount"),
                Arguments.of("missing assigned mechanic", (Executable) () -> {
                    RepairOrder order = new RepairOrder(
                            TestFixtures.car(TestFixtures.client()),
                            OrderPriority.NORMAL,
                            createdAt
                    );
                    order.assignMechanic(null, false);
                }, "Mechanic must not be null")
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "  \t"})
    void carRejectsBlankOrNullVin(String vin) {
        // Given
        Client owner = TestFixtures.client();

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Car(vin, "Test", "Model", 2020, owner)
        );

        // Then
        assertEquals("Car VIN must not be null or blank", exception.getMessage());
    }

    @Test
    void carNormalizesVinToUpperCase() {
        // Given
        Client owner = TestFixtures.client();

        // When
        Car car = new Car("  testvin  ", "Test", "Model", 2020, owner);

        // Then
        assertEquals("TESTVIN", car.getVin());
    }

    @ParameterizedTest
    @MethodSource("invalidYears")
    void carRejectsInvalidYear(int year) {
        // Given
        Client owner = TestFixtures.client();

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Car("TESTVIN", "Test", "Model", year, owner)
        );

        // Then
        assertTrue(exception.getMessage().contains("Car year must be between"));
    }

    static Stream<Integer> invalidYears() {
        return Stream.of(1885, Year.now().getValue() + 1);
    }

    @ParameterizedTest
    @CsvSource({
            "-1.00, 0.00",
            "0.00, -1.00"
    })
    void repairJobRejectsNegativePartsOrLaborCost(String parts, String labor) {
        // Given
        BigDecimal partsCost = new BigDecimal(parts);
        BigDecimal laborCost = new BigDecimal(labor);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RepairJob("Invalid job", laborCost, partsCost)
        );

        // Then
        assertTrue(exception.getMessage().contains("must not be negative"));
    }

    @Test
    void repairJobRejectsNullPartsCost() {
        // Given
        BigDecimal laborCost = BigDecimal.ZERO;

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RepairJob("Invalid job", laborCost, null)
        );

        // Then
        assertEquals("Parts cost must not be null", exception.getMessage());
    }

    @Test
    void repairJobRejectsNullLaborCost() {
        // Given
        BigDecimal partsCost = BigDecimal.ZERO;

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new RepairJob("Invalid job", null, partsCost)
        );

        // Then
        assertEquals("Labor cost must not be null", exception.getMessage());
    }

    @Test
    void repairJobConstructorUsesLaborThenPartsArgumentOrder() {
        RepairJob job = new RepairJob(
                "Test job",
                new BigDecimal("80.00"),
                new BigDecimal("35.00")
        );

        assertEquals(new BigDecimal("80.00"), job.getLaborCost());
        assertEquals(new BigDecimal("35.00"), job.getPartsCost());
    }

    @ParameterizedTest
    @MethodSource("invalidDiscounts")
    void clientDiscountRejectsInvalidPercentages(
            BigDecimal laborPercent,
            BigDecimal partsPercent,
            String expectedField
    ) {
        // Given
        // Values are supplied independently for labor and parts validation.

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new ClientDiscount(laborPercent, partsPercent)
        );

        // Then
        assertTrue(exception.getMessage().contains(expectedField));
    }

    static Stream<Arguments> invalidDiscounts() {
        return Stream.of(
                Arguments.of(new BigDecimal("-5"), BigDecimal.ZERO, "Labor discount"),
                Arguments.of(new BigDecimal("120"), BigDecimal.ZERO, "Labor discount"),
                Arguments.of(null, BigDecimal.ZERO, "Labor discount"),
                Arguments.of(BigDecimal.ZERO, new BigDecimal("-5"), "Parts discount"),
                Arguments.of(BigDecimal.ZERO, new BigDecimal("120"), "Parts discount"),
                Arguments.of(BigDecimal.ZERO, null, "Parts discount")
        );
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "100, 100"
    })
    void clientDiscountAcceptsZeroAndHundredPercent(
            String laborPercent,
            String partsPercent
    ) {
        // Given
        BigDecimal labor = new BigDecimal(laborPercent);
        BigDecimal parts = new BigDecimal(partsPercent);

        // When
        ClientDiscount discount = new ClientDiscount(labor, parts);

        // Then
        assertEquals(labor.setScale(2), discount.getLaborPercent());
        assertEquals(parts.setScale(2), discount.getPartsPercent());
    }

    @Test
    void corporateClientRejectsBlankCompanyName() {
        // Given
        ClientDiscount discount = ClientDiscount.NONE;

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CorporateClient(
                        "Contact",
                        "+380501234567",
                        "contact@example.com",
                        " ",
                        discount
                )
        );

        // Then
        assertEquals("Company name must not be null or blank", exception.getMessage());
    }

    @Test
    void regularClientHasZeroDiscount() {
        // Given
        Client client = TestFixtures.client();

        // When
        ClientDiscount discount = client.getDiscount();

        // Then
        assertEquals(ClientDiscount.NONE, discount);
        assertEquals(BigDecimal.ZERO.setScale(2), discount.getLaborPercent());
        assertEquals(BigDecimal.ZERO.setScale(2), discount.getPartsPercent());
    }

    @Test
    void carServiceRejectsDuplicateVin() {
        // Given
        CarServiceFixture fixture = carServiceFixture();
        Client owner = TestFixtures.client();
        TestFixtures.withId(owner, 1L);
        Car first = TestFixtures.car(owner);
        Car duplicate = new Car(first.getVin(), "Other", "Model", 2021, owner);
        when(fixture.clientManager().existsById(1L)).thenReturn(true);
        when(fixture.carManager().existsByVin(first.getVin())).thenReturn(false, true);
        when(fixture.carManager().save(any(Car.class))).thenAnswer(invocation -> invocation.getArgument(0));
        fixture.service().registerCar(first);

        // When
        DuplicateVinException exception = assertThrows(
                DuplicateVinException.class,
                () -> fixture.service().registerCar(duplicate)
        );

        // Then
        assertTrue(exception.getMessage().contains("already registered"));
    }

    @Test
    void carServiceDoesNotCheckGeneratedClientIdBeforeSaving() {
        // Given
        CarServiceFixture fixture = carServiceFixture();
        Client client = TestFixtures.client();
        TestFixtures.withId(client, 1L);
        when(fixture.clientManager().save(client)).thenReturn(client);

        // When
        Client result = fixture.service().registerClient(client);

        // Then
        assertSame(client, result);
        verify(fixture.clientManager(), never()).existsById(1L);
        verify(fixture.clientManager()).save(client);
    }

    @Test
    void carServiceDoesNotCheckGeneratedMechanicIdBeforeSaving() {
        // Given
        CarServiceFixture fixture = carServiceFixture();
        Mechanic mechanic = TestFixtures.mechanic();
        TestFixtures.withId(mechanic, 1L);
        when(fixture.mechanicManager().save(mechanic)).thenReturn(mechanic);

        // When
        Mechanic result = fixture.service().registerMechanic(mechanic);

        // Then
        assertSame(mechanic, result);
        verify(fixture.mechanicManager(), never()).existsById(1L);
        verify(fixture.mechanicManager()).save(mechanic);
    }

    @Test
    void carServiceRejectsCarWithUnregisteredOwner() {
        // Given
        CarServiceFixture fixture = carServiceFixture();
        Client owner = TestFixtures.client();
        Car car = TestFixtures.car(owner);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> fixture.service().registerCar(car)
        );

        // Then
        assertTrue(exception.getMessage().contains("must be registered first"));
    }

    @Test
    void repairOrderCannotBeApprovedWithoutJobs() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        order.diagnose();

        // When
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                order::approve
        );

        // Then
        assertEquals("An order must contain at least one job before approval", exception.getMessage());
        assertEquals(com.carservice.domain.enums.OrderStatus.DIAGNOSED, order.getStatus());
    }

    @Test
    void repairOrderCannotAddSameJobInstanceTwice() {
        // Given
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        RepairJob job = TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO);
        order.addJob(job);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> order.addJob(job)
        );

        // Then
        assertEquals("Repair job is already part of this order", exception.getMessage());
        assertEquals(1, order.getJobs().size());
    }

    @Test
    void repairOrderCannotCompleteJobFromAnotherOrder() {
        // Given
        RepairOrder first = TestFixtures.order(1L, OrderPriority.NORMAL);
        RepairOrder second = TestFixtures.order(2L, OrderPriority.NORMAL);
        RepairJob firstJob = TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO);
        RepairJob secondJob = TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO);
        first.addJob(firstJob);
        second.addJob(secondJob);
        first.diagnose();
        first.approve();
        Mechanic mechanic = TestFixtures.mechanic();
        first.assignMechanic(mechanic, false);
        first.startProgress(false);

        // When
        RepairJobNotFoundException exception = assertThrows(
                RepairJobNotFoundException.class,
                () -> first.completeJob(999L)
        );

        // Then
        assertEquals("Repair job #999 was not found", exception.getMessage());
        assertFalse(firstJob.isCompleted());
        assertFalse(secondJob.isCompleted());
    }

    @Test
    void repairOrderCompletionValidatesBeforeCheckingArguments() {
        RepairOrder order = TestFixtures.order(1L, OrderPriority.NORMAL);
        order.addJob(TestFixtures.job(BigDecimal.ZERO, BigDecimal.ZERO));
        order.diagnose();
        order.approve();
        order.assignMechanic(TestFixtures.mechanic(), false);
        order.startProgress(false);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> order.complete(null, null)
        );

        assertEquals("All repair jobs must be completed first", exception.getMessage());
    }

    private static CarServiceFixture carServiceFixture() {
        ClientManager clientManager = mock(ClientManager.class);
        CarManager carManager = mock(CarManager.class);
        MechanicManager mechanicManager = mock(MechanicManager.class);
        return new CarServiceFixture(
                new CarService(clientManager, carManager, mechanicManager),
                clientManager,
                carManager,
                mechanicManager
        );
    }

    private record CarServiceFixture(
            CarService service,
            ClientManager clientManager,
            CarManager carManager,
            MechanicManager mechanicManager
    ) {
    }
}

package com.carservice;

import com.carservice.domain.Car;
import com.carservice.domain.Client;
import com.carservice.domain.ClientDiscount;
import com.carservice.domain.CorporateClient;
import com.carservice.domain.Mechanic;
import com.carservice.domain.RepairJob;
import com.carservice.domain.RepairOrder;
import com.carservice.domain.enums.OrderPriority;
import com.carservice.repository.memory.InMemoryCarRepository;
import com.carservice.repository.memory.InMemoryClientRepository;
import com.carservice.repository.memory.InMemoryMechanicRepository;
import com.carservice.service.CarService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Year;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainInvariantTest {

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
                () -> new RepairJob("Invalid job", partsCost, laborCost)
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
                () -> new RepairJob("Invalid job", null, laborCost)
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
                () -> new RepairJob("Invalid job", partsCost, null)
        );

        // Then
        assertEquals("Labor cost must not be null", exception.getMessage());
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
                        1L,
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
    void clientsUseIdForEqualsAndHashCode() {
        // Given
        Client first = new Client(7L, "First", "+380501111111", "first@example.com");
        Client second = new Client(7L, "Second", "+380502222222", "second@example.com");

        // When
        boolean equal = first.equals(second);

        // Then
        assertTrue(equal);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void clientAndCorporateClientWithSameIdAreEqual() {
        // Given
        Client regular = new Client(7L, "Regular", "+380501111111", "regular@example.com");
        CorporateClient corporate = new CorporateClient(
                7L,
                "Corporate",
                "+380502222222",
                "corporate@example.com",
                "Company",
                ClientDiscount.NONE
        );

        // When
        boolean equalBothWays = regular.equals(corporate) && corporate.equals(regular);

        // Then
        assertTrue(equalBothWays);
        assertEquals(regular.hashCode(), corporate.hashCode());
    }

    @Test
    void clientsWithDifferentIdsAreNotEqual() {
        // Given
        Client first = new Client(7L, "First", "+380501111111", "first@example.com");
        Client second = new Client(8L, "Second", "+380502222222", "second@example.com");

        // When
        boolean equal = first.equals(second);

        // Then
        assertFalse(equal);
    }

    @Test
    void carServiceRejectsDuplicateVin() {
        // Given
        CarService service = new CarService(
                new InMemoryClientRepository(),
                new InMemoryCarRepository(),
                new InMemoryMechanicRepository()
        );
        Client owner = TestFixtures.client();
        Car first = TestFixtures.car(owner);
        Car duplicate = new Car(first.getVin(), "Other", "Model", 2021, owner);
        service.registerClient(owner);
        service.registerCar(first);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerCar(duplicate)
        );

        // Then
        assertTrue(exception.getMessage().contains("already registered"));
    }

    @Test
    void carServiceRejectsDuplicateClientId() {
        // Given
        CarService service = new CarService(
                new InMemoryClientRepository(),
                new InMemoryCarRepository(),
                new InMemoryMechanicRepository()
        );
        Client first = TestFixtures.client();
        Client duplicate = new Client(1L, "Duplicate", "+380501234568", "duplicate@example.com");
        service.registerClient(first);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerClient(duplicate)
        );

        // Then
        assertTrue(exception.getMessage().contains("client with id 1"));
    }

    @Test
    void carServiceRejectsDuplicateMechanicId() {
        // Given
        CarService service = new CarService(
                new InMemoryClientRepository(),
                new InMemoryCarRepository(),
                new InMemoryMechanicRepository()
        );
        Mechanic first = TestFixtures.mechanic();
        Mechanic duplicate = new Mechanic(1L, "Duplicate Mechanic", "Specialist");
        service.registerMechanic(first);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerMechanic(duplicate)
        );

        // Then
        assertTrue(exception.getMessage().contains("mechanic with id 1"));
    }

    @Test
    void carServiceRejectsCarWithUnregisteredOwner() {
        // Given
        CarService service = new CarService(
                new InMemoryClientRepository(),
                new InMemoryCarRepository(),
                new InMemoryMechanicRepository()
        );
        Client owner = TestFixtures.client();
        Car car = TestFixtures.car(owner);

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerCar(car)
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
        first.assignMechanic(mechanic);
        first.startProgress();

        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> first.completeJob(secondJob.getId())
        );

        // Then
        assertEquals("Repair job does not belong to this order", exception.getMessage());
        assertFalse(firstJob.isCompleted());
        assertFalse(secondJob.isCompleted());
    }
}

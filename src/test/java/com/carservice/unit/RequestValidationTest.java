package com.carservice.unit;

import com.carservice.domain.enums.OrderPriority;
import com.carservice.web.dto.AddJobRequest;
import com.carservice.web.dto.AddJobsRequest;
import com.carservice.web.dto.AssignMechanicRequest;
import com.carservice.web.dto.CreateCarRequest;
import com.carservice.web.dto.CreateClientRequest;
import com.carservice.web.dto.CreateMechanicRequest;
import com.carservice.web.dto.CreateOrderRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class RequestValidationTest {
    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @MethodSource("invalidRequests")
    void rejectsInvalidRequestValues(Object request, String expectedField) {
        // Given
        // The request and expected validation path are supplied by the parameterized case.

        // When
        var violations = VALIDATOR.validate(request);

        // Then
        assertTrue(
                violations.stream().anyMatch(violation -> {
                    String path = violation.getPropertyPath().toString();
                    return path.equals(expectedField) || path.startsWith(expectedField + ".");
                }),
                () -> "Expected a violation for field " + expectedField
        );
    }

    private static Stream<Arguments> invalidRequests() {
        String tooLong = "x".repeat(256);
        String tooLongVin = "x".repeat(18);
        return Stream.of(
                Arguments.of(new CreateClientRequest("", "Phone", "person@example.com", null, null, null), "name"),
                Arguments.of(new CreateClientRequest(null, "Phone", "person@example.com", null, null, null), "name"),
                Arguments.of(new CreateClientRequest(tooLong, "Phone", "person@example.com", null, null, null), "name"),
                Arguments.of(new CreateClientRequest("Name", " ", "person@example.com", null, null, null), "phone"),
                Arguments.of(new CreateClientRequest("Name", null, "person@example.com", null, null, null), "phone"),
                Arguments.of(new CreateClientRequest("Name", tooLong, "person@example.com", null, null, null), "phone"),
                Arguments.of(new CreateClientRequest("Name", "Phone", "invalid-email", null, null, null), "email"),
                Arguments.of(new CreateClientRequest("Name", "Phone", null, null, null, null), "email"),
                Arguments.of(new CreateClientRequest("Name", "Phone", " ", null, null, null), "email"),
                Arguments.of(new CreateClientRequest("Name", "Phone", tooLong, null, null, null), "email"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "Company", null, null
                ), "corporateFieldsComplete"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "", BigDecimal.ZERO, BigDecimal.ZERO
                ), "corporateFieldsComplete"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", tooLong, BigDecimal.ZERO, BigDecimal.ZERO
                ), "companyName"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "Company",
                        new BigDecimal("-0.01"), BigDecimal.ZERO
                ), "laborDiscountPercent"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "Company",
                        new BigDecimal("100.01"), BigDecimal.ZERO
                ), "laborDiscountPercent"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "Company",
                        BigDecimal.ZERO, new BigDecimal("-0.01")
                ), "partsDiscountPercent"),
                Arguments.of(new CreateClientRequest(
                        "Name", "Phone", "person@example.com", "Company",
                        BigDecimal.ZERO, new BigDecimal("100.01")
                ), "partsDiscountPercent"),
                Arguments.of(new CreateCarRequest(null, "Brand", "Model", 2020, 1L), "vin"),
                Arguments.of(new CreateCarRequest("", "Brand", "Model", 2020, 1L), "vin"),
                Arguments.of(new CreateCarRequest(tooLongVin, "Brand", "Model", 2020, 1L), "vin"),
                Arguments.of(new CreateCarRequest("VIN", null, "Model", 2020, 1L), "brand"),
                Arguments.of(new CreateCarRequest("VIN", " ", "Model", 2020, 1L), "brand"),
                Arguments.of(new CreateCarRequest("VIN", tooLong, "Model", 2020, 1L), "brand"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", null, 2020, 1L), "model"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", "", 2020, 1L), "model"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", tooLong, 2020, 1L), "model"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", "Model", null, 1L), "year"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", "Model", 1885, 1L), "year"),
                Arguments.of(new CreateCarRequest(
                        "VIN", "Brand", "Model", Year.now().getValue() + 1, 1L
                ), "yearNotInFuture"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", "Model", 2020, null), "ownerId"),
                Arguments.of(new CreateCarRequest("VIN", "Brand", "Model", 2020, 0L), "ownerId"),
                Arguments.of(new CreateMechanicRequest(null, "General"), "name"),
                Arguments.of(new CreateMechanicRequest("", "General"), "name"),
                Arguments.of(new CreateMechanicRequest(tooLong, "General"), "name"),
                Arguments.of(new CreateMechanicRequest("Name", null), "specialization"),
                Arguments.of(new CreateMechanicRequest("Name", " "), "specialization"),
                Arguments.of(new CreateMechanicRequest("Name", tooLong), "specialization"),
                Arguments.of(new CreateOrderRequest(null, OrderPriority.NORMAL), "vin"),
                Arguments.of(new CreateOrderRequest("", OrderPriority.NORMAL), "vin"),
                Arguments.of(new CreateOrderRequest(tooLongVin, OrderPriority.NORMAL), "vin"),
                Arguments.of(new CreateOrderRequest("VIN", null), "priority"),
                Arguments.of(new AddJobRequest(null, BigDecimal.ZERO, BigDecimal.ZERO), "description"),
                Arguments.of(new AddJobRequest("", BigDecimal.ZERO, BigDecimal.ZERO), "description"),
                Arguments.of(new AddJobRequest(tooLong, BigDecimal.ZERO, BigDecimal.ZERO), "description"),
                Arguments.of(new AddJobRequest("Job", null, BigDecimal.ZERO), "laborCost"),
                Arguments.of(new AddJobRequest("Job", new BigDecimal("-0.01"), BigDecimal.ZERO), "laborCost"),
                Arguments.of(new AddJobRequest("Job", BigDecimal.ZERO, null), "partsCost"),
                Arguments.of(new AddJobRequest("Job", BigDecimal.ZERO, new BigDecimal("-0.01")), "partsCost"),
                Arguments.of(new AddJobsRequest(null), "jobs"),
                Arguments.of(new AddJobsRequest(List.of()), "jobs"),
                Arguments.of(new AddJobsRequest(Collections.singletonList(null)), "jobs[0]"),
                Arguments.of(new AddJobsRequest(List.of(
                        new AddJobRequest("", BigDecimal.ZERO, BigDecimal.ZERO)
                )), "jobs[0].description"),
                Arguments.of(new AssignMechanicRequest(null), "mechanicId"),
                Arguments.of(new AssignMechanicRequest(0L), "mechanicId"),
                Arguments.of(new AssignMechanicRequest(-1L), "mechanicId")
        );
    }
}

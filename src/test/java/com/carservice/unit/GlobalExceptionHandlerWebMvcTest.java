package com.carservice.unit;

import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.ClientNotFoundException;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.exception.RepairJobNotFoundException;
import com.carservice.web.error.GlobalExceptionHandler;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerWebMvcTest.ExceptionTestController.class)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerWebMvcTest.ExceptionTestController.class})
@Tag("unit")
class GlobalExceptionHandlerWebMvcTest {
    private final MockMvc mockMvc;

    @Autowired
    GlobalExceptionHandlerWebMvcTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @ParameterizedTest
    @MethodSource("exceptionMappings")
    void mapsExceptionsToSanitizedProblemDetails(
            String method,
            String path,
            int expectedStatus,
            String expectedTitle
    ) throws Exception {
        // Given
        MockHttpServletRequestBuilder request = method.equals("POST")
                ? post(path).contentType(MediaType.APPLICATION_JSON)
                : get(path);
        if (path.equals("/__errors/argument-validation")) {
            request.content("{\"name\":\"\"}");
        } else if (path.equals("/__errors/message-not-readable")) {
            request.content("{");
        }

        // When
        var response = mockMvc.perform(request);

        // Then
        response
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").value(expectedTitle))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value(path.split("\\?", 2)[0]))
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("org."))))
                .andExpect(content().string(not(containsString("SELECT"))))
                .andExpect(content().string(not(containsString("at com."))));
    }

    @Test
    void validationProblemListsTheInvalidFieldAndMessage() throws Exception {
        // Given
        MockHttpServletRequestBuilder request = post("/__errors/argument-validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}");

        // When
        var response = mockMvc.perform(request);

        // Then
        response
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
    }

    private static Stream<Arguments> exceptionMappings() {
        return Stream.of(
                Arguments.of("POST", "/__errors/argument-validation", 400, "Bad Request"),
                Arguments.of("GET", "/__errors/handler-method-validation?count=0", 400, "Bad Request"),
                Arguments.of("POST", "/__errors/message-not-readable", 400, "Bad Request"),
                Arguments.of("GET", "/__errors/type-mismatch?count=invalid", 400, "Bad Request"),
                Arguments.of("GET", "/__errors/illegal-argument", 400, "Bad Request"),
                Arguments.of("GET", "/__errors/order-not-found", 404, "Not Found"),
                Arguments.of("GET", "/__errors/car-not-found", 404, "Not Found"),
                Arguments.of("GET", "/__errors/client-not-found", 404, "Not Found"),
                Arguments.of("GET", "/__errors/mechanic-not-found", 404, "Not Found"),
                Arguments.of("GET", "/__errors/job-not-found", 404, "Not Found"),
                Arguments.of("GET", "/__errors/duplicate-vin", 409, "Conflict"),
                Arguments.of("GET", "/__errors/concurrent-update", 409, "Conflict"),
                Arguments.of("GET", "/__errors/illegal-state", 409, "Conflict"),
                Arguments.of("GET", "/__errors/data-integrity", 409, "Conflict"),
                Arguments.of("GET", "/__errors/unexpected", 500, "Internal Server Error")
        );
    }

    @RestController
    @RequestMapping("/__errors")
    public static class ExceptionTestController {
        @PostMapping("/argument-validation")
        public void argumentValidation(@Valid @RequestBody ValidationRequest request) {
        }

        @GetMapping("/handler-method-validation")
        public void handlerMethodValidation(@RequestParam("count") @Min(1) int count) {
        }

        @PostMapping("/message-not-readable")
        public void messageNotReadable(@RequestBody Integer value) {
        }

        @GetMapping("/type-mismatch")
        public void typeMismatch(@RequestParam("count") int count) {
        }

        @GetMapping("/illegal-argument")
        public void illegalArgument() {
            throw new IllegalArgumentException("Invalid request value");
        }

        @GetMapping("/order-not-found")
        public void orderNotFound() {
            throw new OrderNotFoundException(1L);
        }

        @GetMapping("/car-not-found")
        public void carNotFound() {
            throw new CarNotFoundException(1L);
        }

        @GetMapping("/client-not-found")
        public void clientNotFound() {
            throw new ClientNotFoundException(1L);
        }

        @GetMapping("/mechanic-not-found")
        public void mechanicNotFound() {
            throw new MechanicNotFoundException(1L);
        }

        @GetMapping("/job-not-found")
        public void jobNotFound() {
            throw new RepairJobNotFoundException(1L);
        }

        @GetMapping("/duplicate-vin")
        public void duplicateVin() {
            throw new DuplicateVinException("TESTVIN000000001");
        }

        @GetMapping("/concurrent-update")
        public void concurrentUpdate() {
            throw new ConcurrentOrderUpdateException(1L, new IllegalStateException("private cause"));
        }

        @GetMapping("/illegal-state")
        public void illegalState() {
            throw new IllegalStateException("Order cannot be started in its current state");
        }

        @GetMapping("/data-integrity")
        public void dataIntegrity() {
            throw new DataIntegrityViolationException("SELECT private_database_details");
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new RuntimeException("unexpected failure with private details");
        }
    }

    private record ValidationRequest(@NotBlank String name) {
    }
}

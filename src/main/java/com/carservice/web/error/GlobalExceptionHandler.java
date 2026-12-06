package com.carservice.web.error;

import com.carservice.exception.CarNotFoundException;
import com.carservice.exception.ClientNotFoundException;
import com.carservice.exception.ConcurrentOrderUpdateException;
import com.carservice.exception.DuplicateVinException;
import com.carservice.exception.MechanicNotFoundException;
import com.carservice.exception.OrderNotFoundException;
import com.carservice.exception.RepairJobNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleInvalidArguments(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        List<ValidationError> errors = exception.getBindingResult().getAllErrors().stream()
                .map(error -> toValidationError(error, exception.getBindingResult().getObjectName()))
                .toList();
        return problem(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad Request",
                "One or more request fields are invalid.",
                request,
                errors
        );
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleMethodValidation(
            HandlerMethodValidationException exception,
            HttpServletRequest request
    ) {
        List<ValidationError> errors = Stream.concat(
                        exception.getParameterValidationResults().stream()
                                .flatMap(result -> result.getResolvableErrors().stream()
                                        .map(error -> new ValidationError(
                                                Optional.ofNullable(result.getMethodParameter().getParameterName())
                                                        .orElse("parameter"),
                                                Optional.ofNullable(error.getDefaultMessage())
                                                        .orElse("Invalid value")
                                        ))),
                        exception.getCrossParameterValidationResults().stream()
                                .map(error -> new ValidationError(
                                        "parameters",
                                        Optional.ofNullable(error.getDefaultMessage())
                                                .orElse("Invalid value")
                                ))
                )
                .toList();
        return problem(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad Request",
                "One or more request parameters are invalid.",
                request,
                errors
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableMessage(HttpServletRequest request) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad Request",
                "The request body is missing or malformed.",
                request
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad Request",
                "Invalid value for parameter '" + exception.getName() + "'.",
                request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad Request",
                detail(exception, "The request contains an invalid value."),
                request
        );
    }

    @ExceptionHandler({
            OrderNotFoundException.class,
            CarNotFoundException.class,
            ClientNotFoundException.class,
            MechanicNotFoundException.class,
            RepairJobNotFoundException.class
    })
    public ResponseEntity<ProblemDetail> handleNotFound(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "not-found",
                "Not Found",
                detail(exception, "The requested resource was not found."),
                request
        );
    }

    @ExceptionHandler({
            DuplicateVinException.class,
            ConcurrentOrderUpdateException.class,
            IllegalStateException.class,
            DataIntegrityViolationException.class
    })
    public ResponseEntity<ProblemDetail> handleConflict(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        String conflictDetail = "The request conflicts with the current resource state.";
        if (exception instanceof DuplicateVinException) {
            conflictDetail = detail(exception, "A car with this VIN already exists.");
        } else if (exception instanceof ConcurrentOrderUpdateException) {
            conflictDetail = "The order changed while this request was being processed. Retry the request.";
        } else if (exception instanceof IllegalStateException stateException) {
            conflictDetail = detail(
                    stateException,
                    "The operation conflicts with the current resource state."
            );
        } else if (exception instanceof DataIntegrityViolationException) {
            conflictDetail = "The request conflicts with existing data.";
        }
        return problem(
                HttpStatus.CONFLICT,
                "conflict",
                "Conflict",
                conflictDetail,
                request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
            Exception exception,
            HttpServletRequest request
    ) {
        LOGGER.error("Unhandled exception while processing request {}", request.getRequestURI(), exception);
        return problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-server-error",
                "Internal Server Error",
                "Internal server error",
                request
        );
    }

    private ValidationError toValidationError(ObjectError error, String objectName) {
        return new ValidationError(
                error instanceof FieldError fieldError ? fieldError.getField() : objectName,
                Optional.ofNullable(error.getDefaultMessage()).orElse("Invalid value")
        );
    }

    private String detail(Exception exception, String fallback) {
        return Optional.ofNullable(exception.getMessage())
                .filter(message -> !message.isBlank())
                .orElse(fallback);
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String type,
            String title,
            String detail,
            HttpServletRequest request
    ) {
        return problem(status, type, title, detail, request, List.of());
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String type,
            String title,
            String detail,
            HttpServletRequest request,
            List<ValidationError> errors
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:carservice:problem:" + type));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private record ValidationError(String field, String message) {
    }
}

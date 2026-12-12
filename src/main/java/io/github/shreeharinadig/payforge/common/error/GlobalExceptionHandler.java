package io.github.shreeharinadig.payforge.common.error;

import io.github.shreeharinadig.payforge.common.api.ApiError;
import io.github.shreeharinadig.payforge.common.api.ApiResponse;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions into responses in one place, so controllers need no try/catch.
 * The parent class already handles Spring's own errors (bad JSON, wrong method, unknown
 * path and so on). We override it to give those the same response shape.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicate(DuplicateResourceException ex) {
        return error(HttpStatus.CONFLICT, "DUPLICATE_RESOURCE", ex.getMessage());
    }

    @ExceptionHandler(ResourceInUseException.class)
    public ResponseEntity<ApiResponse<Void>> handleInUse(ResourceInUseException ex) {
        return error(HttpStatus.CONFLICT, "RESOURCE_IN_USE", ex.getMessage());
    }

    /** The thing exists but is in the wrong state, for example an order that is already paid. */
    @ExceptionHandler(InvalidStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidState(InvalidStateException ex) {
        return error(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage());
    }

    /** A business rule was broken. The exception carries its own code. */
    @ExceptionHandler(UnprocessableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnprocessable(UnprocessableException ex) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.code(), ex.getMessage());
    }

    /** Another request saved the same row first (see {@code @Version}). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleConcurrentUpdate(OptimisticLockingFailureException ex) {
        return error(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "The data was changed by another request. Read it again and retry");
    }

    /** Anything unexpected: log the details for us, tell the client nothing internal. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong");
    }

    /** A request body failed @Valid. List every problem, in a predictable order. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiError.FieldProblem> problems = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ApiError.FieldProblem(e.getField(), e.getDefaultMessage()))
                .sorted(Comparator.comparing(ApiError.FieldProblem::field)
                        .thenComparing(ApiError.FieldProblem::message))
                .toList();
        ApiError apiError = new ApiError("VALIDATION_FAILED", "Request has invalid fields", problems);
        return new ResponseEntity<>(ApiResponse.failure(apiError), headers, status);
    }

    /** Every other error handled by the parent class ends up here. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known != null ? known.name() : "HTTP_" + status.value();
        String message = known != null ? known.getReasonPhrase() : "Request failed";
        ApiError apiError = new ApiError(code, message, List.of());
        return new ResponseEntity<>(ApiResponse.failure(apiError), headers, status);
    }

    private static ResponseEntity<ApiResponse<Void>> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ApiResponse.failure(new ApiError(code, message, List.of())));
    }
}

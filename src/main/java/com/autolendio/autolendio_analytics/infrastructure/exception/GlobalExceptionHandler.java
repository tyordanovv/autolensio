package com.autolendio.autolendio_analytics.infrastructure.exception;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ErrorResponse;
import com.autolendio.autolendio_analytics.domain.exception.admin.CampaignNotDraftException;
import com.autolendio.autolendio_analytics.domain.exception.car.ImportAlreadyRunningException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperBusyException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperSelectionNotFoundException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage())
        );
        log.debug("Validation failed: path={}, fields={}", ex.getBindingResult().getObjectName(), errors.keySet());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withDetails(
                        "VALIDATION_ERROR",
                        "Validation failed",
                        Map.of("errors", errors)
                ));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getConstraintViolations().forEach(violation -> {
            String path = violation.getPropertyPath().toString();
            errors.put(path.substring(path.lastIndexOf('.') + 1), violation.getMessage());
        });
        log.debug("Constraint violation: fields={}", errors.keySet());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withDetails(
                        "VALIDATION_ERROR",
                        "Invalid request parameters",
                        Map.of("errors", errors)
                ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        assert ex.getRequiredType() != null;
        String requiredType = ex.getRequiredType() != null ? ex.getRequiredType().toString() : "Unknown";
        log.debug("Type mismatch: parameter={}, expectedType={}", ex.getName(), requiredType);

        String message = String.format("Parameter '%s' must be of type %s",
                ex.getName(), requiredType);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of("VALIDATION_ERROR", message));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex
    ) {
        String supportedMethods = ex.getSupportedHttpMethods() != null
                ? ex.getSupportedHttpMethods().toString()
                : "N/A";
        log.warn("Method not supported: method={}, supported={}", ex.getMethod(), supportedMethods);

        String message = String.format(
                "Method '%s' is not supported for this endpoint. Supported methods: %s",
                ex.getMethod(),
                supportedMethods
        );

        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ErrorResponse.withDetails(
                        "METHOD_NOT_ALLOWED",
                        message,
                        Map.of(
                                "method", ex.getMethod(),
                                "supportedMethods", supportedMethods
                        )
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        log.debug("Illegal argument: message={}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of("VALIDATION_ERROR", ex.getMessage()));
    }

    // Without this, @PreAuthorize denials fall into the generic handler and surface as 500s.
    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAuthorizationDenied(AuthorizationDeniedException ex) {
        log.warn("Access denied: message={}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of("FORBIDDEN", "You do not have permission to access this resource"));
    }

    // The scraper runs one scrape at a time, and the lock is shared with the nightly run — so this
    // fires both when another admin beat you to it and when the nightly (21:25, ~2h) is working.
    // It means "retry later"; details.currentRun shows what you collided with. Do not auto-retry.
    @ExceptionHandler(ScraperBusyException.class)
    public ResponseEntity<ErrorResponse> handleScraperBusy(ScraperBusyException ex) {
        log.info("Scrape run rejected — a run is already in progress");

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.withDetails(
                        "SCRAPER_BUSY",
                        ex.getMessage(),
                        Map.of("currentRun", ex.currentRun())
                ));
    }

    // One import per dealer at a time - the worker is a single background thread shared by every
    // dealer, so this also means "retry once your current import finishes".
    @ExceptionHandler(ImportAlreadyRunningException.class)
    public ResponseEntity<ErrorResponse> handleImportAlreadyRunning(ImportAlreadyRunningException ex) {
        log.info("Dealer import rejected — an import is already running for this account");

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of("IMPORT_ALREADY_RUNNING", ex.getMessage()));
    }

    // A campaign is frozen once sent — this fires on a regenerate/edit/send attempt made after
    // the fact, e.g. two admin tabs open on the same campaign.
    @ExceptionHandler(CampaignNotDraftException.class)
    public ResponseEntity<ErrorResponse> handleCampaignNotDraft(CampaignNotDraftException ex) {
        log.info("Campaign action rejected — already sent: {}", ex.getMessage());

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of("CAMPAIGN_NOT_DRAFT", ex.getMessage()));
    }

    @ExceptionHandler(ScraperSelectionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleScraperSelectionNotFound(ScraperSelectionNotFoundException ex) {
        log.info("Scrape run rejected — no matching endpoint: {}", ex.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("NO_MATCHING_ENDPOINTS", ex.getMessage()));
    }

    // Unreachable scraper, rejected token, or manual runs not wired up on its side. None of those are
    // the caller's fault, so this is a 502 rather than something that looks like a bad request.
    @ExceptionHandler(ScraperUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleScraperUnavailable(ScraperUnavailableException ex) {
        log.error("Scraper unavailable: {}", ex.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ErrorResponse.of("SCRAPER_UNAVAILABLE", ex.getMessage()));
    }

    // NotFoundException carries @ResponseStatus(NOT_FOUND), but the Exception.class catch-all
    // below would intercept it first and turn it into a 500 — so it needs its own handler.
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex) {
        log.debug("Not found: message={}", ex.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("NOT_FOUND", ex.getMessage()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        log.debug("No route found: path={}", ex.getResourcePath());

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("NOT_FOUND", "The requested resource was not found"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        log.error("Unhandled exception: type={}, message={}", ex.getClass().getSimpleName(), ex.getMessage(), ex);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "An unexpected error occurred"));
    }
}
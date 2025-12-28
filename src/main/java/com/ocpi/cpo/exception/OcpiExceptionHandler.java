package com.ocpi.cpo.exception;

import com.ocpi.cpo.dto.OcpiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * Global exception handler for OCPI API.
 * Converts exceptions to standard OCPI response format.
 */
@RestControllerAdvice
public class OcpiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(OcpiExceptionHandler.class);

    /**
     * Handles OCPI client exceptions (2xxx status codes).
     */
    @ExceptionHandler(OcpiClientException.class)
    public ResponseEntity<OcpiResponse<Void>> handleClientError(OcpiClientException ex) {
        log.warn("Client error: {} (OCPI status: {})", ex.getMessage(), ex.getOcpiStatusCode());
        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(OcpiResponse.error(ex.getOcpiStatusCode(), ex.getMessage()));
    }

    /**
     * Handles unauthorized exceptions.
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<OcpiResponse<Void>> handleUnauthorized(UnauthorizedException ex) {
        log.warn("Unauthorized access: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(OcpiResponse.error(ex.getOcpiStatusCode(), ex.getMessage()));
    }

    /**
     * Handles OCPI server exceptions (3xxx status codes).
     */
    @ExceptionHandler(OcpiServerException.class)
    public ResponseEntity<OcpiResponse<Void>> handleServerError(OcpiServerException ex) {
        log.error("Server error: {} (OCPI status: {})", ex.getMessage(), ex.getOcpiStatusCode());
        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(OcpiResponse.error(ex.getOcpiStatusCode(), ex.getMessage()));
    }

    /**
     * Handles validation errors from @Valid annotations.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<OcpiResponse<Void>> handleValidationError(MethodArgumentNotValidException ex) {
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        
        log.warn("Validation error: {}", errors);
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(OcpiResponse.error(OcpiClientException.INVALID_PARAMETERS, errors));
    }

    /**
     * Handles 404 not found errors.
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<OcpiResponse<Void>> handleNotFound(NoHandlerFoundException ex) {
        log.warn("Resource not found: {}", ex.getRequestURL());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(OcpiResponse.error(OcpiClientException.UNKNOWN_LOCATION, 
                        "Resource not found: " + ex.getRequestURL()));
    }

    /**
     * Handles all other unexpected exceptions.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<OcpiResponse<Void>> handleGenericError(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(OcpiResponse.error(OcpiServerException.GENERIC_SERVER_ERROR, 
                        "Internal server error"));
    }
}

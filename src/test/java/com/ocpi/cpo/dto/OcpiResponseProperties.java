package com.ocpi.cpo.dto;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.StringLength;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Property-based tests for OcpiResponse.
 * 
 * **Feature: ocpi-cpo-simulator, Property 14: Response Envelope Correctness**
 * **Validates: Requirements 9.1, 9.2, 9.3, 9.4**
 * 
 * For any API response, the envelope SHALL contain:
 * - status_code (1000 for success, 2xxx for client error, 3xxx for server error)
 * - timestamp in ISO 8601 format
 * - data field for successful responses
 */
class OcpiResponseProperties {

    /**
     * Property: Success responses always have status_code 1000 and contain data.
     * Validates: Requirements 9.1, 9.2
     */
    @Property(tries = 100)
    void successResponsesHaveCorrectStatusCodeAndData(
            @ForAll @StringLength(min = 1, max = 100) String data) {
        
        OcpiResponse<String> response = OcpiResponse.success(data);
        
        // Status code must be 1000 for success
        assert response.getStatusCode() == 1000 : 
            "Success response must have status_code 1000";
        
        // Data must be present and match input
        assert response.getData() != null : 
            "Success response must contain data";
        assert response.getData().equals(data) : 
            "Success response data must match input";
        
        // Must be identified as success
        assert response.isSuccess() : 
            "isSuccess() must return true for success responses";
    }

    /**
     * Property: All responses have valid ISO 8601 timestamps.
     * Validates: Requirements 9.1
     */
    @Property(tries = 100)
    void allResponsesHaveValidIso8601Timestamp(
            @ForAll @StringLength(min = 0, max = 50) String data) {
        
        OcpiResponse<String> response = OcpiResponse.success(data);
        
        String timestamp = response.getTimestamp();
        
        // Timestamp must be present
        assert timestamp != null : 
            "Response must have a timestamp";
        
        // Timestamp must be valid ISO 8601 format
        try {
            Instant parsed = Instant.parse(timestamp);
            assert parsed != null : 
                "Timestamp must be parseable as ISO 8601";
        } catch (DateTimeParseException e) {
            throw new AssertionError("Timestamp '" + timestamp + "' is not valid ISO 8601 format", e);
        }
    }

    /**
     * Property: Client error responses have status_code in 2xxx range.
     * Validates: Requirements 9.3
     */
    @Property(tries = 100)
    void clientErrorResponsesHaveCorrectStatusCodeRange(
            @ForAll @IntRange(min = 2000, max = 2999) int statusCode,
            @ForAll @StringLength(min = 1, max = 200) String message) {
        
        OcpiResponse<Void> response = OcpiResponse.clientError(statusCode, message);
        
        // Status code must be in 2xxx range
        assert response.getStatusCode() >= 2000 && response.getStatusCode() < 3000 : 
            "Client error status_code must be in 2xxx range";
        
        // Message must be present
        assert response.getStatusMessage() != null : 
            "Error response must have status_message";
        assert response.getStatusMessage().equals(message) : 
            "Error message must match input";
        
        // Data should be null for error responses
        assert response.getData() == null : 
            "Error response should not contain data";
        
        // Must be identified as client error
        assert response.isClientError() : 
            "isClientError() must return true for client error responses";
        assert !response.isSuccess() : 
            "isSuccess() must return false for error responses";
    }

    /**
     * Property: Server error responses have status_code in 3xxx range.
     * Validates: Requirements 9.4
     */
    @Property(tries = 100)
    void serverErrorResponsesHaveCorrectStatusCodeRange(
            @ForAll @IntRange(min = 3000, max = 3999) int statusCode,
            @ForAll @StringLength(min = 1, max = 200) String message) {
        
        OcpiResponse<Void> response = OcpiResponse.serverError(statusCode, message);
        
        // Status code must be in 3xxx range
        assert response.getStatusCode() >= 3000 && response.getStatusCode() < 4000 : 
            "Server error status_code must be in 3xxx range";
        
        // Message must be present
        assert response.getStatusMessage() != null : 
            "Error response must have status_message";
        
        // Data should be null for error responses
        assert response.getData() == null : 
            "Error response should not contain data";
        
        // Must be identified as server error
        assert response.isServerError() : 
            "isServerError() must return true for server error responses";
        assert !response.isSuccess() : 
            "isSuccess() must return false for error responses";
    }

    /**
     * Property: Error responses with invalid status code ranges are rejected.
     * Validates: Requirements 9.3, 9.4
     */
    @Property(tries = 100)
    void invalidClientErrorStatusCodeIsRejected(
            @ForAll @IntRange(min = 0, max = 1999) int invalidStatusCode,
            @ForAll @StringLength(min = 1, max = 100) String message) {
        
        try {
            OcpiResponse.clientError(invalidStatusCode, message);
            throw new AssertionError("Should reject status code " + invalidStatusCode + " for client error");
        } catch (IllegalArgumentException e) {
            // Expected behavior
        }
    }

    /**
     * Property: Error responses with invalid server status code ranges are rejected.
     * Validates: Requirements 9.3, 9.4
     */
    @Property(tries = 100)
    void invalidServerErrorStatusCodeIsRejected(
            @ForAll @IntRange(min = 0, max = 2999) int invalidStatusCode,
            @ForAll @StringLength(min = 1, max = 100) String message) {
        
        try {
            OcpiResponse.serverError(invalidStatusCode, message);
            throw new AssertionError("Should reject status code " + invalidStatusCode + " for server error");
        } catch (IllegalArgumentException e) {
            // Expected behavior
        }
    }

    /**
     * Property: Response status classification is mutually exclusive.
     * Validates: Requirements 9.2, 9.3, 9.4
     */
    @Property(tries = 100)
    void responseStatusClassificationIsMutuallyExclusive(
            @ForAll("validStatusCodes") int statusCode,
            @ForAll @StringLength(min = 0, max = 50) String message) {
        
        OcpiResponse<String> response = new OcpiResponse<>(
                statusCode, message, null, Instant.now().toString());
        
        int trueCount = 0;
        if (response.isSuccess()) trueCount++;
        if (response.isClientError()) trueCount++;
        if (response.isServerError()) trueCount++;
        
        // Exactly one classification should be true for valid status codes
        if (statusCode == 1000 || (statusCode >= 2000 && statusCode < 4000)) {
            assert trueCount == 1 : 
                "Exactly one status classification should be true for status code " + statusCode;
        }
    }

    @Provide
    Arbitrary<Integer> validStatusCodes() {
        return Arbitraries.oneOf(
                Arbitraries.just(1000),
                Arbitraries.integers().between(2000, 2999),
                Arbitraries.integers().between(3000, 3999)
        );
    }
}

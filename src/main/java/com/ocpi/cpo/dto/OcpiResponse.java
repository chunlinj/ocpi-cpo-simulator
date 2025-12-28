package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

/**
 * Standard OCPI response envelope.
 * All OCPI API responses are wrapped in this envelope format.
 * 
 * @param <T> The type of data contained in the response
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OcpiResponse<T> {

    /**
     * OCPI status code.
     * 1000 = Success
     * 2xxx = Client error
     * 3xxx = Server error
     */
    @JsonProperty("status_code")
    private int statusCode;

    /**
     * Optional status message providing additional information.
     */
    @JsonProperty("status_message")
    private String statusMessage;

    /**
     * The actual response data. Null for error responses.
     */
    private T data;

    /**
     * ISO 8601 formatted timestamp of when the response was generated.
     */
    private String timestamp;

    public OcpiResponse() {
    }

    public OcpiResponse(int statusCode, String statusMessage, T data, String timestamp) {
        this.statusCode = statusCode;
        this.statusMessage = statusMessage;
        this.data = data;
        this.timestamp = timestamp;
    }

    /**
     * Creates a successful response with data.
     * Status code is set to 1000 (Success).
     *
     * @param data The response data
     * @param <T>  The type of data
     * @return OcpiResponse with success status and data
     */
    public static <T> OcpiResponse<T> success(T data) {
        return new OcpiResponse<>(1000, null, data, formatTimestamp(Instant.now()));
    }

    /**
     * Creates a successful response with data and a custom message.
     *
     * @param data    The response data
     * @param message Optional success message
     * @param <T>     The type of data
     * @return OcpiResponse with success status, data, and message
     */
    public static <T> OcpiResponse<T> success(T data, String message) {
        return new OcpiResponse<>(1000, message, data, formatTimestamp(Instant.now()));
    }

    /**
     * Creates an error response.
     *
     * @param statusCode OCPI status code (2xxx for client error, 3xxx for server error)
     * @param message    Error message describing the issue
     * @param <T>        The type of data (typically Void for errors)
     * @return OcpiResponse with error status and message
     */
    public static <T> OcpiResponse<T> error(int statusCode, String message) {
        return new OcpiResponse<>(statusCode, message, null, formatTimestamp(Instant.now()));
    }

    /**
     * Creates a client error response (2xxx range).
     *
     * @param statusCode OCPI status code in 2xxx range
     * @param message    Error message
     * @param <T>        The type of data
     * @return OcpiResponse with client error status
     */
    public static <T> OcpiResponse<T> clientError(int statusCode, String message) {
        if (statusCode < 2000 || statusCode >= 3000) {
            throw new IllegalArgumentException("Client error status code must be in 2xxx range");
        }
        return error(statusCode, message);
    }

    /**
     * Creates a server error response (3xxx range).
     *
     * @param statusCode OCPI status code in 3xxx range
     * @param message    Error message
     * @param <T>        The type of data
     * @return OcpiResponse with server error status
     */
    public static <T> OcpiResponse<T> serverError(int statusCode, String message) {
        if (statusCode < 3000 || statusCode >= 4000) {
            throw new IllegalArgumentException("Server error status code must be in 3xxx range");
        }
        return error(statusCode, message);
    }

    /**
     * Formats an Instant to ISO 8601 format.
     */
    private static String formatTimestamp(Instant instant) {
        return DateTimeFormatter.ISO_INSTANT.format(instant);
    }

    /**
     * Checks if this response represents a successful operation.
     */
    public boolean isSuccess() {
        return statusCode == 1000;
    }

    /**
     * Checks if this response represents a client error.
     */
    public boolean isClientError() {
        return statusCode >= 2000 && statusCode < 3000;
    }

    /**
     * Checks if this response represents a server error.
     */
    public boolean isServerError() {
        return statusCode >= 3000 && statusCode < 4000;
    }

    // Getters and Setters
    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public void setStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }
}

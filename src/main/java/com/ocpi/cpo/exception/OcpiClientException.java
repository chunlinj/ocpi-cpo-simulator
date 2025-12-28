package com.ocpi.cpo.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception for client-side errors (2xxx OCPI status codes).
 * Used when the request is invalid or cannot be processed due to client error.
 */
public class OcpiClientException extends OcpiException {

    /**
     * Generic client error (2000).
     */
    public static final int GENERIC_CLIENT_ERROR = 2000;

    /**
     * Invalid or missing parameters (2001).
     */
    public static final int INVALID_PARAMETERS = 2001;

    /**
     * Not enough information (2002).
     */
    public static final int NOT_ENOUGH_INFORMATION = 2002;

    /**
     * Unknown location (2003).
     */
    public static final int UNKNOWN_LOCATION = 2003;

    public OcpiClientException(String message) {
        super(message, GENERIC_CLIENT_ERROR, HttpStatus.BAD_REQUEST);
    }

    public OcpiClientException(String message, int ocpiStatusCode) {
        super(message, ocpiStatusCode, HttpStatus.BAD_REQUEST);
    }

    public OcpiClientException(String message, int ocpiStatusCode, HttpStatus httpStatus) {
        super(message, ocpiStatusCode, httpStatus);
    }

    public OcpiClientException(String message, Throwable cause) {
        super(message, cause, GENERIC_CLIENT_ERROR, HttpStatus.BAD_REQUEST);
    }

    /**
     * Creates an exception for resource not found.
     */
    public static OcpiClientException notFound(String resourceType, String id) {
        return new OcpiClientException(
                resourceType + " not found: " + id,
                UNKNOWN_LOCATION,
                HttpStatus.NOT_FOUND
        );
    }

    /**
     * Creates an exception for resource not found with custom message.
     */
    public static OcpiClientException notFound(String message) {
        return new OcpiClientException(
                message,
                UNKNOWN_LOCATION,
                HttpStatus.NOT_FOUND
        );
    }

    /**
     * Creates an exception for invalid parameters.
     */
    public static OcpiClientException invalidParameters(String message) {
        return new OcpiClientException(message, INVALID_PARAMETERS, HttpStatus.BAD_REQUEST);
    }
}

package com.ocpi.cpo.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception for server-side errors (3xxx OCPI status codes).
 * Used when the server encounters an internal error.
 */
public class OcpiServerException extends OcpiException {

    /**
     * Generic server error (3000).
     */
    public static final int GENERIC_SERVER_ERROR = 3000;

    /**
     * Unable to use client's API (3001).
     */
    public static final int UNABLE_TO_USE_CLIENT_API = 3001;

    /**
     * Unsupported version (3002).
     */
    public static final int UNSUPPORTED_VERSION = 3002;

    /**
     * No matching endpoints (3003).
     */
    public static final int NO_MATCHING_ENDPOINTS = 3003;

    public OcpiServerException(String message) {
        super(message, GENERIC_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public OcpiServerException(String message, int ocpiStatusCode) {
        super(message, ocpiStatusCode, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public OcpiServerException(String message, Throwable cause) {
        super(message, cause, GENERIC_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * Creates an exception for internal server error.
     */
    public static OcpiServerException internalError(String message) {
        return new OcpiServerException(message);
    }

    /**
     * Creates an exception for unsupported version.
     */
    public static OcpiServerException unsupportedVersion(String version) {
        return new OcpiServerException("Unsupported OCPI version: " + version, UNSUPPORTED_VERSION);
    }
}

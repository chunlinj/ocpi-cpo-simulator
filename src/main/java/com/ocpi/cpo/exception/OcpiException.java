package com.ocpi.cpo.exception;

import org.springframework.http.HttpStatus;

/**
 * Base exception for all OCPI-related errors.
 */
public abstract class OcpiException extends RuntimeException {

    private final int ocpiStatusCode;
    private final HttpStatus httpStatus;

    protected OcpiException(String message, int ocpiStatusCode, HttpStatus httpStatus) {
        super(message);
        this.ocpiStatusCode = ocpiStatusCode;
        this.httpStatus = httpStatus;
    }

    protected OcpiException(String message, Throwable cause, int ocpiStatusCode, HttpStatus httpStatus) {
        super(message, cause);
        this.ocpiStatusCode = ocpiStatusCode;
        this.httpStatus = httpStatus;
    }

    public int getOcpiStatusCode() {
        return ocpiStatusCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}

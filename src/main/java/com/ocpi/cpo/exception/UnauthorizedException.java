package com.ocpi.cpo.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception for authentication/authorization failures.
 * Thrown when the Authorization header is missing, malformed, or contains an invalid token.
 */
public class UnauthorizedException extends OcpiException {

    /**
     * OCPI status code for unauthorized access.
     */
    public static final int UNAUTHORIZED_STATUS_CODE = 2001;

    public UnauthorizedException() {
        super("Invalid or missing authorization token", UNAUTHORIZED_STATUS_CODE, HttpStatus.UNAUTHORIZED);
    }

    public UnauthorizedException(String message) {
        super(message, UNAUTHORIZED_STATUS_CODE, HttpStatus.UNAUTHORIZED);
    }

    /**
     * Creates an exception for missing Authorization header.
     */
    public static UnauthorizedException missingToken() {
        return new UnauthorizedException("Missing Authorization header");
    }

    /**
     * Creates an exception for invalid token format.
     */
    public static UnauthorizedException invalidTokenFormat() {
        return new UnauthorizedException("Invalid Authorization header format. Expected: Token <token>");
    }

    /**
     * Creates an exception for invalid/unknown token.
     */
    public static UnauthorizedException invalidToken() {
        return new UnauthorizedException("Invalid or expired token");
    }
}

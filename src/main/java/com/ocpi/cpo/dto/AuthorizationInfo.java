package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

/**
 * OCPI 2.2.1 AuthorizationInfo object.
 * Contains information about the authorization status of a token.
 * Requirements: 7.3, 7.4, 7.5
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthorizationInfo {

    /**
     * Status of the authorization.
     */
    private AllowedType allowed;

    /**
     * Reference to the token that was authorized.
     */
    private TokenInfo token;

    /**
     * Optional location reference if authorization is location-specific.
     */
    private LocationReferences location;

    /**
     * Optional authorization reference for tracking.
     */
    @JsonProperty("authorization_reference")
    private String authorizationReference;

    /**
     * Optional information about the authorization.
     */
    private DisplayText info;

    /**
     * Enum for authorization status.
     */
    public enum AllowedType {
        ALLOWED,
        BLOCKED,
        EXPIRED,
        NO_CREDIT,
        NOT_ALLOWED
    }

    /**
     * Token information in authorization response.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TokenInfo {
        private String uid;
        private String type;
        @JsonProperty("contract_id")
        private String contractId;
    }

    /**
     * Display text for user information.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DisplayText {
        private String language;
        private String text;
    }
}

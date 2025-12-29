package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * OCPI 2.2.1 StartSession command.
 * Command to start a charging session.
 * Requirements: 6.1
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StartSessionCommand {

    /**
     * URL to send the async result to.
     */
    @NotBlank
    @JsonProperty("response_url")
    private String responseUrl;

    /**
     * Token to use for this session.
     */
    @NotNull
    @Valid
    private Token token;

    /**
     * Location ID where to start the session.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("location_id")
    private String locationId;

    /**
     * EVSE UID where to start the session.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("evse_uid")
    private String evseUid;

    /**
     * Optional connector ID.
     */
    @Size(max = 36)
    @JsonProperty("connector_id")
    private String connectorId;

    /**
     * Optional authorization reference from eMSP.
     */
    @Size(max = 36)
    @JsonProperty("authorization_reference")
    private String authorizationReference;

    /**
     * Token information for the command.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Token {
        @JsonProperty("country_code")
        private String countryCode;

        @JsonProperty("party_id")
        private String partyId;

        @NotBlank
        @Size(max = 36)
        private String uid;

        @NotBlank
        private String type;

        @JsonProperty("contract_id")
        private String contractId;

        private String issuer;

        private Boolean valid;

        private String whitelist;

        @JsonProperty("last_updated")
        private String lastUpdated;
    }
}

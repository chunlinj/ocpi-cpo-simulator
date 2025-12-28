package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

/**
 * OCPI 2.2.1 ReserveNow command.
 * Command to reserve an EVSE.
 * Requirements: 6.3
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReserveNowCommand {

    /**
     * URL to send the async result to.
     */
    @NotBlank
    @JsonProperty("response_url")
    private String responseUrl;

    /**
     * Token to use for this reservation.
     */
    @NotNull
    private Token token;

    /**
     * Expiry date/time of the reservation.
     */
    @NotNull
    @JsonProperty("expiry_date")
    private Instant expiryDate;

    /**
     * Reservation ID assigned by the eMSP.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("reservation_id")
    private String reservationId;

    /**
     * Location ID where to reserve.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("location_id")
    private String locationId;

    /**
     * EVSE UID to reserve.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("evse_uid")
    private String evseUid;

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
        @NotBlank
        @Size(max = 36)
        private String uid;

        @NotBlank
        private String type;

        @JsonProperty("contract_id")
        private String contractId;
    }
}

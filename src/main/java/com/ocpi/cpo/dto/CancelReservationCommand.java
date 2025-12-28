package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * OCPI 2.2.1 CancelReservation command.
 * Command to cancel an existing reservation.
 * Requirements: 6.4
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CancelReservationCommand {

    /**
     * URL to send the async result to.
     */
    @NotBlank
    @JsonProperty("response_url")
    private String responseUrl;

    /**
     * Reservation ID to cancel.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("reservation_id")
    private String reservationId;
}

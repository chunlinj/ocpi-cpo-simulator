package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * OCPI 2.2.1 UnlockConnector command.
 * Command to unlock a connector.
 * Requirements: 6.5
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnlockConnectorCommand {

    /**
     * URL to send the async result to.
     */
    @NotBlank
    @JsonProperty("response_url")
    private String responseUrl;

    /**
     * Location ID where the connector is.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("location_id")
    private String locationId;

    /**
     * EVSE UID where the connector is.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("evse_uid")
    private String evseUid;

    /**
     * Connector ID to unlock.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("connector_id")
    private String connectorId;
}

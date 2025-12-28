package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * OCPI 2.2.1 StopSession command.
 * Command to stop a charging session.
 * Requirements: 6.2
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StopSessionCommand {

    /**
     * URL to send the async result to.
     */
    @NotBlank
    @JsonProperty("response_url")
    private String responseUrl;

    /**
     * Session ID to stop.
     */
    @NotBlank
    @Size(max = 36)
    @JsonProperty("session_id")
    private String sessionId;
}

package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

/**
 * OCPI 2.2.1 CommandResponse object.
 * Immediate response to a command request.
 * Requirements: 6.6
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CommandResponse {

    /**
     * Response status indicating if the command was accepted.
     */
    private CommandResponseType result;

    /**
     * Timeout in seconds for the command to complete.
     */
    private Integer timeout;

    /**
     * Optional message providing additional information.
     */
    private DisplayText message;

    /**
     * Enum for command response types.
     * Requirements: 6.6
     */
    public enum CommandResponseType {
        /** Command accepted and will be executed */
        ACCEPTED,
        /** Reservation was canceled successfully */
        CANCELED_RESERVATION,
        /** EVSE is currently occupied */
        EVSE_OCCUPIED,
        /** EVSE is inoperative */
        EVSE_INOPERATIVE,
        /** Command execution failed */
        FAILED,
        /** Command is not supported */
        NOT_SUPPORTED,
        /** Command was rejected */
        REJECTED,
        /** Command timed out */
        TIMEOUT,
        /** Unknown reservation ID */
        UNKNOWN_RESERVATION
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

    /**
     * Create an ACCEPTED response.
     */
    public static CommandResponse accepted(int timeout) {
        return CommandResponse.builder()
                .result(CommandResponseType.ACCEPTED)
                .timeout(timeout)
                .build();
    }

    /**
     * Create an ACCEPTED response with message.
     */
    public static CommandResponse accepted(int timeout, String message) {
        return CommandResponse.builder()
                .result(CommandResponseType.ACCEPTED)
                .timeout(timeout)
                .message(DisplayText.builder().language("en").text(message).build())
                .build();
    }

    /**
     * Create a REJECTED response.
     */
    public static CommandResponse rejected(String reason) {
        return CommandResponse.builder()
                .result(CommandResponseType.REJECTED)
                .message(DisplayText.builder().language("en").text(reason).build())
                .build();
    }

    /**
     * Create a response with specific type.
     */
    public static CommandResponse of(CommandResponseType type, String message) {
        return CommandResponse.builder()
                .result(type)
                .message(DisplayText.builder().language("en").text(message).build())
                .build();
    }
}

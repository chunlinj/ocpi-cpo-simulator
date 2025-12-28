package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

/**
 * OCPI 2.2.1 CommandResult object.
 * Async callback result sent to eMSP after command execution completes.
 * Requirements: 6.7
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CommandResult {

    /**
     * Result of the command execution.
     */
    private CommandResultType result;

    /**
     * Optional message providing additional information.
     */
    private CommandResponse.DisplayText message;

    /**
     * Enum for command result types.
     * Requirements: 6.7
     */
    public enum CommandResultType {
        /** Command was accepted and executed successfully */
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
     * Create a successful result.
     */
    public static CommandResult success() {
        return CommandResult.builder()
                .result(CommandResultType.ACCEPTED)
                .build();
    }

    /**
     * Create a successful result with message.
     */
    public static CommandResult success(String message) {
        return CommandResult.builder()
                .result(CommandResultType.ACCEPTED)
                .message(CommandResponse.DisplayText.builder()
                        .language("en")
                        .text(message)
                        .build())
                .build();
    }

    /**
     * Create a failed result.
     */
    public static CommandResult failed(String reason) {
        return CommandResult.builder()
                .result(CommandResultType.FAILED)
                .message(CommandResponse.DisplayText.builder()
                        .language("en")
                        .text(reason)
                        .build())
                .build();
    }

    /**
     * Create a result with specific type.
     */
    public static CommandResult of(CommandResultType type, String message) {
        return CommandResult.builder()
                .result(type)
                .message(CommandResponse.DisplayText.builder()
                        .language("en")
                        .text(message)
                        .build())
                .build();
    }
}

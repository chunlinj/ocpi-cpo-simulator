package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.*;
import com.ocpi.cpo.service.CommandsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * OCPI Commands Controller.
 * Handles remote commands from eMSPs.
 * Requirements: 6.1, 6.2, 6.3, 6.4, 6.5, 6.6
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/commands")
@RequiredArgsConstructor
@Slf4j
public class CommandsController {

    private final CommandsService commandsService;

    /**
     * POST /ocpi/2.2.1/cpo/commands/START_SESSION
     * Start a charging session.
     * Requirements: 6.1, 6.6
     *
     * @param command The start session command
     * @return Command response with ACCEPTED or rejection status
     */
    @PostMapping("/START_SESSION")
    public ResponseEntity<OcpiResponse<CommandResponse>> startSession(
            @Valid @RequestBody StartSessionCommand command) {
        
        log.info("POST /ocpi/2.2.1/cpo/commands/START_SESSION - EVSE: {}", command.getEvseUid());
        
        CommandResponse response = commandsService.startSession(command);
        return ResponseEntity.ok(OcpiResponse.success(response));
    }

    /**
     * POST /ocpi/2.2.1/cpo/commands/STOP_SESSION
     * Stop a charging session.
     * Requirements: 6.2, 6.6
     *
     * @param command The stop session command
     * @return Command response with ACCEPTED or rejection status
     */
    @PostMapping("/STOP_SESSION")
    public ResponseEntity<OcpiResponse<CommandResponse>> stopSession(
            @Valid @RequestBody StopSessionCommand command) {
        
        log.info("POST /ocpi/2.2.1/cpo/commands/STOP_SESSION - Session: {}", command.getSessionId());
        
        CommandResponse response = commandsService.stopSession(command);
        return ResponseEntity.ok(OcpiResponse.success(response));
    }

    /**
     * POST /ocpi/2.2.1/cpo/commands/RESERVE_NOW
     * Reserve an EVSE.
     * Requirements: 6.3, 6.6
     *
     * @param command The reserve now command
     * @return Command response with ACCEPTED or rejection status
     */
    @PostMapping("/RESERVE_NOW")
    public ResponseEntity<OcpiResponse<CommandResponse>> reserveNow(
            @Valid @RequestBody ReserveNowCommand command) {
        
        log.info("POST /ocpi/2.2.1/cpo/commands/RESERVE_NOW - EVSE: {}", command.getEvseUid());
        
        CommandResponse response = commandsService.reserveNow(command);
        return ResponseEntity.ok(OcpiResponse.success(response));
    }

    /**
     * POST /ocpi/2.2.1/cpo/commands/CANCEL_RESERVATION
     * Cancel an existing reservation.
     * Requirements: 6.4, 6.6
     *
     * @param command The cancel reservation command
     * @return Command response with CANCELED_RESERVATION or rejection status
     */
    @PostMapping("/CANCEL_RESERVATION")
    public ResponseEntity<OcpiResponse<CommandResponse>> cancelReservation(
            @Valid @RequestBody CancelReservationCommand command) {
        
        log.info("POST /ocpi/2.2.1/cpo/commands/CANCEL_RESERVATION - Reservation: {}", 
                command.getReservationId());
        
        CommandResponse response = commandsService.cancelReservation(command);
        return ResponseEntity.ok(OcpiResponse.success(response));
    }

    /**
     * POST /ocpi/2.2.1/cpo/commands/UNLOCK_CONNECTOR
     * Unlock a connector.
     * Requirements: 6.5, 6.6
     *
     * @param command The unlock connector command
     * @return Command response with ACCEPTED or rejection status
     */
    @PostMapping("/UNLOCK_CONNECTOR")
    public ResponseEntity<OcpiResponse<CommandResponse>> unlockConnector(
            @Valid @RequestBody UnlockConnectorCommand command) {
        
        log.info("POST /ocpi/2.2.1/cpo/commands/UNLOCK_CONNECTOR - Connector: {}/{}/{}",
                command.getLocationId(), command.getEvseUid(), command.getConnectorId());
        
        CommandResponse response = commandsService.unlockConnector(command);
        return ResponseEntity.ok(OcpiResponse.success(response));
    }
}

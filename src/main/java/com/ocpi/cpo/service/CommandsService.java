package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.*;
import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.EvseRepository;
import com.ocpi.cpo.repository.ReservationRepository;
import com.ocpi.cpo.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for handling OCPI Commands.
 * Processes remote commands from eMSPs.
 * Requirements: 6.1, 6.2, 6.3, 6.4, 6.5, 6.6, 6.7
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommandsService {

    private final EvseRepository evseRepository;
    private final SessionRepository sessionRepository;
    private final ReservationRepository reservationRepository;
    private final PushService pushService;

    /** Default timeout for command execution in seconds */
    private static final int DEFAULT_TIMEOUT = 30;

    /**
     * Process START_SESSION command.
     * Requirements: 6.1, 6.6, 6.7
     *
     * @param command The start session command
     * @return Command response with ACCEPTED or rejection status
     */
    @Transactional
    public CommandResponse startSession(StartSessionCommand command) {
        log.info("Processing START_SESSION command for EVSE: {}", command.getEvseUid());

        // Validate EVSE exists
        Optional<Evse> evseOpt = evseRepository.findById(command.getEvseUid());
        if (evseOpt.isEmpty()) {
            log.warn("EVSE not found: {}", command.getEvseUid());
            CommandResponse response = CommandResponse.rejected("EVSE not found: " + command.getEvseUid());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "EVSE not found: " + command.getEvseUid()));
            return response;
        }

        Evse evse = evseOpt.get();

        // Check EVSE status
        if (evse.getStatus() == EvseStatus.INOPERATIVE || 
            evse.getStatus() == EvseStatus.OUTOFORDER) {
            log.warn("EVSE {} is inoperative", command.getEvseUid());
            CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.EVSE_INOPERATIVE,
                    "EVSE is not operational");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.EVSE_INOPERATIVE, "EVSE is not operational"));
            return response;
        }

        if (evse.getStatus() == EvseStatus.CHARGING) {
            log.warn("EVSE {} is occupied", command.getEvseUid());
            CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.EVSE_OCCUPIED,
                    "EVSE is currently in use");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.EVSE_OCCUPIED, "EVSE is currently in use"));
            return response;
        }

        // Create a new session
        Session session = Session.builder()
                .id(UUID.randomUUID().toString())
                .countryCode(evse.getLocation() != null ? evse.getLocation().getCountryCode() : "NL")
                .partyId(evse.getLocation() != null ? evse.getLocation().getPartyId() : "CPO")
                .startDateTime(Instant.now())
                .kwh(BigDecimal.ZERO)
                .tokenUid(command.getToken().getUid())
                .tokenType(command.getToken().getType())
                .authMethod(AuthMethod.COMMAND)
                .authorizationReference(command.getAuthorizationReference())
                .locationId(command.getLocationId())
                .evseUid(command.getEvseUid())
                .connectorId(command.getConnectorId() != null ? command.getConnectorId() : "1")
                .currency("EUR")
                .status(SessionStatus.ACTIVE)
                .lastUpdated(Instant.now())
                .build();

        sessionRepository.save(session);

        // Update EVSE status to CHARGING
        evse.setStatus(EvseStatus.CHARGING);
        evse.setLastUpdated(Instant.now());
        evseRepository.save(evse);

        // Clear any existing reservation for this EVSE
        reservationRepository.deleteByEvseUid(command.getEvseUid());

        log.info("Session {} started for EVSE {}", session.getId(), command.getEvseUid());
        
        // Send async callback (Requirements: 6.7)
        sendCommandCallback(command.getResponseUrl(), CommandResult.success("Session started: " + session.getId()));
        
        return CommandResponse.accepted(DEFAULT_TIMEOUT, "Session started: " + session.getId());
    }

    /**
     * Process STOP_SESSION command.
     * Requirements: 6.2, 6.6, 6.7
     *
     * @param command The stop session command
     * @return Command response with ACCEPTED or rejection status
     */
    @Transactional
    public CommandResponse stopSession(StopSessionCommand command) {
        log.info("Processing STOP_SESSION command for session: {}", command.getSessionId());

        // Find the session
        Optional<Session> sessionOpt = sessionRepository.findById(command.getSessionId());
        if (sessionOpt.isEmpty()) {
            log.warn("Session not found: {}", command.getSessionId());
            CommandResponse response = CommandResponse.rejected("Session not found: " + command.getSessionId());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "Session not found: " + command.getSessionId()));
            return response;
        }

        Session session = sessionOpt.get();

        // Check if session can be stopped
        if (session.getStatus() == SessionStatus.COMPLETED) {
            log.warn("Session {} is already completed", command.getSessionId());
            CommandResponse response = CommandResponse.rejected("Session is already completed");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "Session is already completed"));
            return response;
        }

        if (session.getStatus() == SessionStatus.INVALID) {
            log.warn("Session {} is invalid", command.getSessionId());
            CommandResponse response = CommandResponse.rejected("Session is invalid");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "Session is invalid"));
            return response;
        }

        // Complete the session
        session.setStatus(SessionStatus.COMPLETED);
        session.setEndDateTime(Instant.now());
        session.setLastUpdated(Instant.now());
        sessionRepository.save(session);

        // Update EVSE status back to AVAILABLE
        Optional<Evse> evseOpt = evseRepository.findById(session.getEvseUid());
        if (evseOpt.isPresent()) {
            Evse evse = evseOpt.get();
            evse.setStatus(EvseStatus.AVAILABLE);
            evse.setLastUpdated(Instant.now());
            evseRepository.save(evse);
        }

        log.info("Session {} stopped", command.getSessionId());
        
        // Send async callback (Requirements: 6.7)
        sendCommandCallback(command.getResponseUrl(), CommandResult.success("Session stopped"));
        
        return CommandResponse.accepted(DEFAULT_TIMEOUT, "Session stopped");
    }

    /**
     * Process RESERVE_NOW command.
     * Requirements: 6.3, 6.6, 6.7
     *
     * @param command The reserve now command
     * @return Command response with ACCEPTED or rejection status
     */
    @Transactional
    public CommandResponse reserveNow(ReserveNowCommand command) {
        log.info("Processing RESERVE_NOW command for EVSE: {}", command.getEvseUid());

        // Validate EVSE exists
        Optional<Evse> evseOpt = evseRepository.findById(command.getEvseUid());
        if (evseOpt.isEmpty()) {
            log.warn("EVSE not found: {}", command.getEvseUid());
            CommandResponse response = CommandResponse.rejected("EVSE not found: " + command.getEvseUid());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "EVSE not found: " + command.getEvseUid()));
            return response;
        }

        Evse evse = evseOpt.get();

        // Check EVSE status - only AVAILABLE EVSEs can be reserved
        if (evse.getStatus() != EvseStatus.AVAILABLE) {
            if (evse.getStatus() == EvseStatus.INOPERATIVE || 
                evse.getStatus() == EvseStatus.OUTOFORDER) {
                log.warn("EVSE {} is inoperative", command.getEvseUid());
                CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.EVSE_INOPERATIVE,
                        "EVSE is not operational");
                sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                        CommandResult.CommandResultType.EVSE_INOPERATIVE, "EVSE is not operational"));
                return response;
            }
            if (evse.getStatus() == EvseStatus.CHARGING || 
                evse.getStatus() == EvseStatus.RESERVED) {
                log.warn("EVSE {} is occupied or reserved", command.getEvseUid());
                CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.EVSE_OCCUPIED,
                        "EVSE is currently in use or reserved");
                sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                        CommandResult.CommandResultType.EVSE_OCCUPIED, "EVSE is currently in use or reserved"));
                return response;
            }
            // For any other non-AVAILABLE status (BLOCKED, PLANNED, REMOVED, UNKNOWN)
            log.warn("EVSE {} is not available (status: {})", command.getEvseUid(), evse.getStatus());
            CommandResponse response = CommandResponse.rejected("EVSE is not available: " + evse.getStatus());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "EVSE is not available: " + evse.getStatus()));
            return response;
        }

        // Check expiry date is in the future
        if (command.getExpiryDate().isBefore(Instant.now())) {
            log.warn("Reservation expiry date is in the past");
            CommandResponse response = CommandResponse.rejected("Expiry date must be in the future");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "Expiry date must be in the future"));
            return response;
        }

        // Create reservation
        Reservation reservation = Reservation.builder()
                .id(command.getReservationId())
                .evse(evse)
                .tokenUid(command.getToken().getUid())
                .expiryDate(command.getExpiryDate())
                .createdAt(Instant.now())
                .build();

        reservationRepository.save(reservation);

        // Update EVSE status to RESERVED
        evse.setStatus(EvseStatus.RESERVED);
        evse.setLastUpdated(Instant.now());
        evseRepository.save(evse);

        log.info("Reservation {} created for EVSE {}", command.getReservationId(), command.getEvseUid());
        
        // Send async callback (Requirements: 6.7)
        sendCommandCallback(command.getResponseUrl(), CommandResult.success("Reservation created"));
        
        return CommandResponse.accepted(DEFAULT_TIMEOUT, "Reservation created");
    }

    /**
     * Process CANCEL_RESERVATION command.
     * Requirements: 6.4, 6.6, 6.7
     *
     * @param command The cancel reservation command
     * @return Command response with CANCELED_RESERVATION or rejection status
     */
    @Transactional
    public CommandResponse cancelReservation(CancelReservationCommand command) {
        log.info("Processing CANCEL_RESERVATION command for reservation: {}", command.getReservationId());

        // Find the reservation
        Optional<Reservation> reservationOpt = reservationRepository.findById(command.getReservationId());
        if (reservationOpt.isEmpty()) {
            log.warn("Reservation not found: {}", command.getReservationId());
            CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.UNKNOWN_RESERVATION,
                    "Reservation not found: " + command.getReservationId());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.UNKNOWN_RESERVATION, 
                    "Reservation not found: " + command.getReservationId()));
            return response;
        }

        Reservation reservation = reservationOpt.get();
        String evseUid = reservation.getEvseUid();

        // Delete the reservation
        reservationRepository.delete(reservation);

        // Update EVSE status back to AVAILABLE
        Optional<Evse> evseOpt = evseRepository.findById(evseUid);
        if (evseOpt.isPresent()) {
            Evse evse = evseOpt.get();
            if (evse.getStatus() == EvseStatus.RESERVED) {
                evse.setStatus(EvseStatus.AVAILABLE);
                evse.setLastUpdated(Instant.now());
                evseRepository.save(evse);
            }
        }

        log.info("Reservation {} canceled", command.getReservationId());
        
        // Send async callback (Requirements: 6.7)
        sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                CommandResult.CommandResultType.CANCELED_RESERVATION, "Reservation canceled"));
        
        return CommandResponse.of(CommandResponse.CommandResponseType.CANCELED_RESERVATION,
                "Reservation canceled");
    }

    /**
     * Process UNLOCK_CONNECTOR command.
     * Requirements: 6.5, 6.6, 6.7
     *
     * @param command The unlock connector command
     * @return Command response with ACCEPTED or rejection status
     */
    @Transactional
    public CommandResponse unlockConnector(UnlockConnectorCommand command) {
        log.info("Processing UNLOCK_CONNECTOR command for connector: {}/{}/{}",
                command.getLocationId(), command.getEvseUid(), command.getConnectorId());

        // Validate EVSE exists
        Optional<Evse> evseOpt = evseRepository.findById(command.getEvseUid());
        if (evseOpt.isEmpty()) {
            log.warn("EVSE not found: {}", command.getEvseUid());
            CommandResponse response = CommandResponse.rejected("EVSE not found: " + command.getEvseUid());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "EVSE not found: " + command.getEvseUid()));
            return response;
        }

        Evse evse = evseOpt.get();

        // Check EVSE status
        if (evse.getStatus() == EvseStatus.INOPERATIVE || 
            evse.getStatus() == EvseStatus.OUTOFORDER) {
            log.warn("EVSE {} is inoperative", command.getEvseUid());
            CommandResponse response = CommandResponse.of(CommandResponse.CommandResponseType.EVSE_INOPERATIVE,
                    "EVSE is not operational");
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.EVSE_INOPERATIVE, "EVSE is not operational"));
            return response;
        }

        // Validate connector exists
        boolean connectorExists = evse.getConnectors().stream()
                .anyMatch(c -> c.getId().equals(command.getConnectorId()));
        
        if (!connectorExists) {
            log.warn("Connector not found: {}", command.getConnectorId());
            CommandResponse response = CommandResponse.rejected("Connector not found: " + command.getConnectorId());
            sendCommandCallback(command.getResponseUrl(), CommandResult.of(
                    CommandResult.CommandResultType.REJECTED, "Connector not found: " + command.getConnectorId()));
            return response;
        }

        // In a real implementation, this would send a command to the physical charger
        // For simulation, we just accept the command
        log.info("Connector {}/{}/{} unlock command accepted",
                command.getLocationId(), command.getEvseUid(), command.getConnectorId());
        
        // Send async callback (Requirements: 6.7)
        sendCommandCallback(command.getResponseUrl(), CommandResult.success("Unlock command sent to charger"));
        
        return CommandResponse.accepted(DEFAULT_TIMEOUT, "Unlock command sent to charger");
    }

    /**
     * Helper method to send command callback asynchronously.
     * Requirements: 6.7
     *
     * @param responseUrl The callback URL
     * @param result The command result
     */
    private void sendCommandCallback(String responseUrl, CommandResult result) {
        if (responseUrl != null && !responseUrl.isEmpty()) {
            pushService.sendCommandCallback(responseUrl, result);
        }
    }
}

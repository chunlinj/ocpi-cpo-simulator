package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.EvseRepository;
import com.ocpi.cpo.repository.LocationRepository;
import com.ocpi.cpo.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for simulating charging scenarios.
 * Manages charging session lifecycle and EVSE status changes.
 * Requirements: 8.2, 8.3, 8.4, 8.5
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ScenarioSimulator {

    private final SessionRepository sessionRepository;
    private final EvseRepository evseRepository;
    private final LocationRepository locationRepository;
    private final SessionsService sessionsService;
    private final CdrsService cdrsService;
    private final PushService pushService;

    /** Map of active charging sessions being simulated */
    private final Map<String, ChargingSimulation> activeSimulations = new ConcurrentHashMap<>();

    /** Random generator for simulation values */
    private final Random random = new Random();

    /** Default charging power in kW for simulation */
    private static final double DEFAULT_CHARGING_POWER_KW = 50.0;

    /** Simulation update interval in milliseconds */
    private static final long SIMULATION_INTERVAL_MS = 10000; // 10 seconds

    /** Energy price per kWh for cost calculation */
    private static final BigDecimal ENERGY_PRICE_PER_KWH = new BigDecimal("1.20");

    private static final String DEFAULT_COUNTRY_CODE = "CN";
    private static final String DEFAULT_PARTY_ID = "CPO";
    private static final String DEFAULT_CURRENCY = "CNY";

    /**
     * Internal class to track charging simulation state.
     */
    private static class ChargingSimulation {
        String sessionId;
        String evseUid;
        double chargingPowerKw;
        Instant startTime;
        BigDecimal targetKwh;
        boolean active;

        ChargingSimulation(String sessionId, String evseUid, double chargingPowerKw, BigDecimal targetKwh) {
            this.sessionId = sessionId;
            this.evseUid = evseUid;
            this.chargingPowerKw = chargingPowerKw;
            this.startTime = Instant.now();
            this.targetKwh = targetKwh;
            this.active = true;
        }
    }

    /**
     * Start a charging scenario for an EVSE.
     * Requirements: 8.2
     *
     * @param evseUid The EVSE UID to start charging on
     * @param tokenUid The token UID for authorization
     * @return The session ID of the created charging session
     */
    @Transactional
    public String startChargingScenario(String evseUid, String tokenUid) {
        log.info("Starting charging scenario for EVSE: {} with token: {}", evseUid, tokenUid);

        // Find the EVSE
        Evse evse = evseRepository.findById(evseUid)
                .orElseThrow(() -> new IllegalArgumentException("EVSE not found: " + evseUid));

        // Check if EVSE is available
        if (evse.getStatus() != EvseStatus.AVAILABLE && evse.getStatus() != EvseStatus.RESERVED) {
            throw new IllegalStateException("EVSE is not available for charging: " + evse.getStatus());
        }

        // Get connector info
        Connector connector = evse.getConnectors().isEmpty() ? null : evse.getConnectors().get(0);
        String connectorId = connector != null ? connector.getId() : "1";

        // Determine charging power based on connector
        double chargingPowerKw = DEFAULT_CHARGING_POWER_KW;
        if (connector != null && connector.getMaxElectricPower() != null) {
            chargingPowerKw = connector.getMaxElectricPower() / 1000.0;
        }

        // Create session
        String sessionId = UUID.randomUUID().toString();
        Session session = Session.builder()
                .id(sessionId)
                .countryCode(DEFAULT_COUNTRY_CODE)
                .partyId(DEFAULT_PARTY_ID)
                .startDateTime(Instant.now())
                .kwh(BigDecimal.ZERO)
                .tokenUid(tokenUid)
                .tokenType(TokenType.RFID.name())
                .authMethod(AuthMethod.WHITELIST)
                .locationId(evse.getLocation().getId())
                .evseUid(evseUid)
                .connectorId(connectorId)
                .currency(DEFAULT_CURRENCY)
                .status(SessionStatus.ACTIVE)
                .lastUpdated(Instant.now())
                .build();

        session = sessionRepository.save(session);

        // Update EVSE status to CHARGING
        simulateEvseStatusChange(evseUid, EvseStatus.CHARGING);

        // Generate random target energy (20-80 kWh)
        BigDecimal targetKwh = BigDecimal.valueOf(20 + random.nextDouble() * 60)
                .setScale(4, RoundingMode.HALF_UP);

        // Register simulation
        ChargingSimulation simulation = new ChargingSimulation(sessionId, evseUid, chargingPowerKw, targetKwh);
        activeSimulations.put(sessionId, simulation);

        log.info("Started charging session {} with target {} kWh at {} kW", 
                sessionId, targetKwh, chargingPowerKw);

        // Push session to eMSPs
        pushService.pushSession(session);

        return sessionId;
    }

    /**
     * Simulate charging progress for all active sessions.
     * Called periodically by scheduler.
     * Requirements: 8.2, 8.4
     */
    @Scheduled(fixedRate = SIMULATION_INTERVAL_MS)
    @Transactional
    public void simulateAllChargingProgress() {
        if (activeSimulations.isEmpty()) {
            return;
        }

        log.debug("Simulating charging progress for {} active sessions", activeSimulations.size());

        List<String> completedSessions = new ArrayList<>();

        for (Map.Entry<String, ChargingSimulation> entry : activeSimulations.entrySet()) {
            String sessionId = entry.getKey();
            ChargingSimulation simulation = entry.getValue();

            if (!simulation.active) {
                completedSessions.add(sessionId);
                continue;
            }

            try {
                boolean completed = simulateChargingProgress(sessionId);
                if (completed) {
                    completedSessions.add(sessionId);
                }
            } catch (Exception e) {
                log.error("Error simulating charging progress for session {}: {}", sessionId, e.getMessage());
            }
        }

        // Remove completed sessions
        completedSessions.forEach(activeSimulations::remove);
    }

    /**
     * Simulate charging progress for a specific session.
     * Requirements: 8.2, 8.4
     *
     * @param sessionId The session ID to update
     * @return true if charging is complete, false otherwise
     */
    @Transactional
    public boolean simulateChargingProgress(String sessionId) {
        ChargingSimulation simulation = activeSimulations.get(sessionId);
        if (simulation == null || !simulation.active) {
            return true;
        }

        Optional<Session> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            log.warn("Session not found: {}", sessionId);
            simulation.active = false;
            return true;
        }

        Session session = sessionOpt.get();

        // Calculate energy added since last update (based on power and time)
        // Using simulation interval as time delta
        double hoursElapsed = SIMULATION_INTERVAL_MS / 3600000.0;
        
        // Add some randomness to charging rate (90-110% of nominal power)
        double actualPower = simulation.chargingPowerKw * (0.9 + random.nextDouble() * 0.2);
        double energyAdded = actualPower * hoursElapsed;

        // Update session energy (monotonically increasing - Property 6)
        BigDecimal newKwh = session.getKwh().add(BigDecimal.valueOf(energyAdded))
                .setScale(4, RoundingMode.HALF_UP);

        // Calculate cost
        BigDecimal totalCost = newKwh.multiply(ENERGY_PRICE_PER_KWH)
                .setScale(2, RoundingMode.HALF_UP);

        // Check if target reached
        if (newKwh.compareTo(simulation.targetKwh) >= 0) {
            log.info("Session {} reached target energy {} kWh", sessionId, simulation.targetKwh);
            stopChargingScenario(sessionId);
            return true;
        }

        // Update session
        session.setKwh(newKwh);
        session.setTotalCost(totalCost);
        session.setLastUpdated(Instant.now());
        sessionRepository.save(session);

        log.debug("Session {} updated: {} kWh, {} {}", 
                sessionId, newKwh, totalCost, session.getCurrency());

        // Push update to eMSPs
        pushService.pushSession(session);

        return false;
    }

    /**
     * Stop a charging scenario.
     * Requirements: 8.2
     *
     * @param sessionId The session ID to stop
     */
    @Transactional
    public void stopChargingScenario(String sessionId) {
        log.info("Stopping charging scenario for session: {}", sessionId);

        ChargingSimulation simulation = activeSimulations.get(sessionId);
        if (simulation != null) {
            simulation.active = false;
        }

        Optional<Session> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            log.warn("Session not found: {}", sessionId);
            return;
        }

        Session session = sessionOpt.get();

        // Complete the session
        session.setStatus(SessionStatus.COMPLETED);
        session.setEndDateTime(Instant.now());
        session.setLastUpdated(Instant.now());
        sessionRepository.save(session);

        // Update EVSE status back to AVAILABLE
        if (simulation != null) {
            simulateEvseStatusChange(simulation.evseUid, EvseStatus.AVAILABLE);
        }

        // Generate CDR
        try {
            cdrsService.createCdr(session);
        } catch (Exception e) {
            log.error("Failed to create CDR for session {}: {}", sessionId, e.getMessage());
        }

        // Push final session update
        pushService.pushSession(session);

        // Remove from active simulations
        activeSimulations.remove(sessionId);

        log.info("Charging scenario stopped for session: {}, final energy: {} kWh", 
                sessionId, session.getKwh());
    }

    /**
     * Simulate an EVSE status change.
     * Requirements: 8.3
     *
     * @param evseUid The EVSE UID
     * @param newStatus The new status to set
     */
    @Transactional
    public void simulateEvseStatusChange(String evseUid, EvseStatus newStatus) {
        log.info("Simulating EVSE {} status change to {}", evseUid, newStatus);

        // Validate that newStatus is a valid OCPI EvseStatus (Property 13)
        // This is implicitly validated by using the enum type

        Optional<Evse> evseOpt = evseRepository.findById(evseUid);
        if (evseOpt.isEmpty()) {
            log.warn("EVSE not found: {}", evseUid);
            return;
        }

        Evse evse = evseOpt.get();
        EvseStatus oldStatus = evse.getStatus();

        evse.setStatus(newStatus);
        evse.setLastUpdated(Instant.now());
        evseRepository.save(evse);

        // Update location's lastUpdated
        Location location = evse.getLocation();
        if (location != null) {
            location.setLastUpdated(Instant.now());
            locationRepository.save(location);

            // Push location update to eMSPs
            pushService.pushLocation(location);
        }

        log.info("EVSE {} status changed from {} to {}", evseUid, oldStatus, newStatus);
    }

    /**
     * Simulate an error scenario for an EVSE.
     * Requirements: 8.5
     *
     * @param evseUid The EVSE UID
     */
    @Transactional
    public void simulateErrorScenario(String evseUid) {
        log.info("Simulating error scenario for EVSE: {}", evseUid);

        // Set EVSE to OUTOFORDER
        simulateEvseStatusChange(evseUid, EvseStatus.OUTOFORDER);

        // If there's an active session on this EVSE, mark it as invalid
        activeSimulations.values().stream()
                .filter(sim -> sim.evseUid.equals(evseUid) && sim.active)
                .forEach(sim -> {
                    sim.active = false;
                    Optional<Session> sessionOpt = sessionRepository.findById(sim.sessionId);
                    sessionOpt.ifPresent(session -> {
                        session.setStatus(SessionStatus.INVALID);
                        session.setEndDateTime(Instant.now());
                        session.setLastUpdated(Instant.now());
                        sessionRepository.save(session);
                        pushService.pushSession(session);
                    });
                });
    }

    /**
     * Get the number of active charging simulations.
     *
     * @return Number of active simulations
     */
    public int getActiveSimulationCount() {
        return (int) activeSimulations.values().stream()
                .filter(sim -> sim.active)
                .count();
    }

    /**
     * Get all active session IDs.
     *
     * @return Set of active session IDs
     */
    public Set<String> getActiveSessionIds() {
        return new HashSet<>(activeSimulations.keySet());
    }

    /**
     * Check if a session is being simulated.
     *
     * @param sessionId The session ID to check
     * @return true if the session is being simulated
     */
    public boolean isSessionActive(String sessionId) {
        ChargingSimulation simulation = activeSimulations.get(sessionId);
        return simulation != null && simulation.active;
    }
}

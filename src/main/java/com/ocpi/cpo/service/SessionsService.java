package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.entity.SessionStatus;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for managing OCPI Sessions.
 * Handles session lifecycle: creation, updates, and completion.
 * Requirements: 4.1, 4.2, 4.3, 4.4
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionsService {

    private final SessionRepository sessionRepository;
    private final PushService pushService;

    /**
     * Get all sessions with pagination and optional date filtering.
     * Requirements: 4.4
     *
     * @param pageable Pagination parameters
     * @param dateFrom Optional filter for sessions modified after this timestamp
     * @return Page of sessions
     */
    @Transactional(readOnly = true)
    public Page<Session> getSessions(Pageable pageable, Instant dateFrom) {
        log.debug("Getting sessions with pagination: {}, dateFrom: {}", pageable, dateFrom);
        
        if (dateFrom != null) {
            return sessionRepository.findByLastUpdatedGreaterThanEqual(dateFrom, pageable);
        }
        return sessionRepository.findAll(pageable);
    }

    /**
     * Get total count of sessions, optionally filtered by date.
     * Requirements: 4.4
     *
     * @param dateFrom Optional filter for sessions modified after this timestamp
     * @return Total count of sessions
     */
    @Transactional(readOnly = true)
    public long getTotalCount(Instant dateFrom) {
        if (dateFrom != null) {
            return sessionRepository.countByLastUpdatedGreaterThanEqual(dateFrom);
        }
        return sessionRepository.count();
    }

    /**
     * Get a specific session by ID.
     * Requirements: 4.4
     *
     * @param sessionId The session ID
     * @return Optional containing the session if found
     */
    @Transactional(readOnly = true)
    public Optional<Session> getSession(String sessionId) {
        log.debug("Getting session: {}", sessionId);
        return sessionRepository.findById(sessionId);
    }

    /**
     * Create a new charging session.
     * Requirements: 4.1
     *
     * @param session The session to create
     * @return The created session
     */
    @Transactional
    public Session createSession(Session session) {
        log.info("Creating session for token: {} at EVSE: {}", session.getTokenUid(), session.getEvseUid());
        
        // Generate ID if not provided
        if (session.getId() == null || session.getId().isEmpty()) {
            session.setId(UUID.randomUUID().toString());
        }
        
        // Set initial values
        session.setStatus(SessionStatus.PENDING);
        session.setKwh(BigDecimal.ZERO);
        session.setStartDateTime(Instant.now());
        session.setLastUpdated(Instant.now());
        
        Session savedSession = sessionRepository.save(session);
        
        // Push session to registered eMSPs (Requirements: 4.1)
        pushService.pushSession(savedSession);
        
        return savedSession;
    }

    /**
     * Update a session with new energy consumption and cost.
     * Requirements: 4.2
     *
     * @param sessionId The session ID
     * @param newKwh The new energy consumption (must be >= current kwh)
     * @param totalCost The updated total cost
     * @return The updated session
     * @throws OcpiClientException if session not found or kwh decreases
     */
    @Transactional
    public Session updateSession(String sessionId, BigDecimal newKwh, BigDecimal totalCost) {
        log.info("Updating session: {} with kwh: {}, cost: {}", sessionId, newKwh, totalCost);
        
        Session session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Session %s not found", sessionId), 2003));
        
        // Validate energy monotonicity (Property 6)
        if (newKwh != null && newKwh.compareTo(session.getKwh()) < 0) {
            throw new OcpiClientException(
                    String.format("Energy cannot decrease: current=%s, new=%s", 
                            session.getKwh(), newKwh), 2000);
        }
        
        // Update session
        if (newKwh != null) {
            session.setKwh(newKwh);
        }
        if (totalCost != null) {
            session.setTotalCost(totalCost);
        }
        
        // Transition from PENDING to ACTIVE if charging has started
        if (session.getStatus() == SessionStatus.PENDING && 
                newKwh != null && newKwh.compareTo(BigDecimal.ZERO) > 0) {
            session.setStatus(SessionStatus.ACTIVE);
        }
        
        session.setLastUpdated(Instant.now());
        
        Session savedSession = sessionRepository.save(session);
        
        // Push session update to registered eMSPs (Requirements: 4.1)
        pushService.pushSession(savedSession);
        
        return savedSession;
    }

    /**
     * Start a session (transition from PENDING to ACTIVE).
     * Requirements: 4.1
     *
     * @param sessionId The session ID
     * @return The updated session
     * @throws OcpiClientException if session not found or invalid state
     */
    @Transactional
    public Session startSession(String sessionId) {
        log.info("Starting session: {}", sessionId);
        
        Session session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Session %s not found", sessionId), 2003));
        
        if (session.getStatus() != SessionStatus.PENDING) {
            throw new OcpiClientException(
                    String.format("Cannot start session in status: %s", session.getStatus()), 2000);
        }
        
        session.setStatus(SessionStatus.ACTIVE);
        session.setLastUpdated(Instant.now());
        
        Session savedSession = sessionRepository.save(session);
        
        // Push session update to registered eMSPs (Requirements: 4.1)
        pushService.pushSession(savedSession);
        
        return savedSession;
    }

    /**
     * Complete a charging session.
     * Requirements: 4.3
     *
     * @param sessionId The session ID
     * @return The completed session
     * @throws OcpiClientException if session not found or invalid state
     */
    @Transactional
    public Session completeSession(String sessionId) {
        log.info("Completing session: {}", sessionId);
        
        Session session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Session %s not found", sessionId), 2003));
        
        // Validate state transition (Property 7)
        if (session.getStatus() != SessionStatus.ACTIVE && 
                session.getStatus() != SessionStatus.PENDING) {
            throw new OcpiClientException(
                    String.format("Cannot complete session in status: %s", session.getStatus()), 2000);
        }
        
        session.setStatus(SessionStatus.COMPLETED);
        session.setEndDateTime(Instant.now());
        session.setLastUpdated(Instant.now());
        
        Session savedSession = sessionRepository.save(session);
        
        // Push session update to registered eMSPs (Requirements: 4.1)
        pushService.pushSession(savedSession);
        
        return savedSession;
    }

    /**
     * Save a session directly.
     * Used for testing and data initialization.
     *
     * @param session The session to save
     * @return The saved session
     */
    @Transactional
    public Session saveSession(Session session) {
        session.setLastUpdated(Instant.now());
        return sessionRepository.save(session);
    }
}

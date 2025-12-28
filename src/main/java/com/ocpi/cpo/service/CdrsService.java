package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.Cdr;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.entity.SessionStatus;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.CdrRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for managing OCPI CDRs (Charge Detail Records).
 * Handles CDR retrieval and generation from completed sessions.
 * Requirements: 5.1, 5.2, 5.3, 5.4
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CdrsService {

    private final CdrRepository cdrRepository;
    private final PushService pushService;

    /**
     * Get all CDRs with pagination and optional date filtering.
     * Requirements: 5.3
     *
     * @param pageable Pagination parameters
     * @param dateFrom Optional filter for CDRs modified after this timestamp
     * @return Page of CDRs
     */
    @Transactional(readOnly = true)
    public Page<Cdr> getCdrs(Pageable pageable, Instant dateFrom) {
        log.debug("Getting CDRs with pagination: {}, dateFrom: {}", pageable, dateFrom);
        
        if (dateFrom != null) {
            return cdrRepository.findByLastUpdatedGreaterThanEqual(dateFrom, pageable);
        }
        return cdrRepository.findAll(pageable);
    }

    /**
     * Get total count of CDRs, optionally filtered by date.
     * Requirements: 5.3
     *
     * @param dateFrom Optional filter for CDRs modified after this timestamp
     * @return Total count of CDRs
     */
    @Transactional(readOnly = true)
    public long getTotalCount(Instant dateFrom) {
        if (dateFrom != null) {
            return cdrRepository.countByLastUpdatedGreaterThanEqual(dateFrom);
        }
        return cdrRepository.count();
    }

    /**
     * Get a specific CDR by ID.
     * Requirements: 5.3
     *
     * @param cdrId The CDR ID
     * @return Optional containing the CDR if found
     */
    @Transactional(readOnly = true)
    public Optional<Cdr> getCdr(String cdrId) {
        log.debug("Getting CDR: {}", cdrId);
        return cdrRepository.findById(cdrId);
    }


    /**
     * Create a CDR from a completed session.
     * Requirements: 5.1, 5.4
     *
     * @param session The completed session
     * @return The created CDR
     * @throws OcpiClientException if session is not completed or missing required data
     */
    @Transactional
    public Cdr createCdr(Session session) {
        log.info("Creating CDR for session: {}", session.getId());
        
        // Validate session is completed
        if (session.getStatus() != SessionStatus.COMPLETED) {
            throw new OcpiClientException(
                    String.format("Cannot create CDR for session in status: %s", session.getStatus()), 2000);
        }
        
        // Validate required fields
        if (session.getEndDateTime() == null) {
            throw new OcpiClientException("Session must have end_date_time to create CDR", 2000);
        }
        
        // Calculate total time in hours
        Duration duration = Duration.between(session.getStartDateTime(), session.getEndDateTime());
        BigDecimal totalTimeHours = BigDecimal.valueOf(duration.toSeconds())
                .divide(BigDecimal.valueOf(3600), 4, RoundingMode.HALF_UP);
        
        // Calculate total cost if not set (simple energy-based calculation)
        BigDecimal totalCost = session.getTotalCost();
        if (totalCost == null) {
            // Default rate: 0.30 per kWh
            totalCost = session.getKwh().multiply(new BigDecimal("0.30"))
                    .setScale(4, RoundingMode.HALF_UP);
        }
        
        Cdr cdr = Cdr.builder()
                .id(UUID.randomUUID().toString())
                .countryCode(session.getCountryCode())
                .partyId(session.getPartyId())
                .startDateTime(session.getStartDateTime())
                .endDateTime(session.getEndDateTime())
                .sessionId(session.getId())
                .tokenUid(session.getTokenUid())
                .tokenType(session.getTokenType())
                .authMethod(session.getAuthMethod())
                .authorizationReference(session.getAuthorizationReference())
                .locationId(session.getLocationId())
                .evseUid(session.getEvseUid())
                .connectorId(session.getConnectorId())
                .meterId(session.getMeterId())
                .currency(session.getCurrency())
                .totalCost(totalCost)
                .totalEnergy(session.getKwh())
                .totalTime(totalTimeHours)
                .totalEnergyCost(totalCost) // Simplified: all cost is energy cost
                .credit(false)
                .lastUpdated(Instant.now())
                .build();
        
        Cdr savedCdr = cdrRepository.save(cdr);
        
        // Push CDR to registered eMSPs (Requirements: 5.2)
        pushService.pushCdr(savedCdr);
        
        return savedCdr;
    }

    /**
     * Create a Credit CDR to reverse/correct an existing CDR.
     * Requirements: 5.1
     *
     * @param originalCdrId The ID of the original CDR to credit
     * @param remark Optional remark explaining the credit
     * @return The created Credit CDR
     * @throws OcpiClientException if original CDR not found
     */
    @Transactional
    public Cdr createCreditCdr(String originalCdrId, String remark) {
        log.info("Creating Credit CDR for original CDR: {}", originalCdrId);
        
        Cdr originalCdr = cdrRepository.findById(originalCdrId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Original CDR %s not found", originalCdrId), 2003));
        
        // Create credit CDR with negated costs
        Cdr creditCdr = Cdr.builder()
                .id(UUID.randomUUID().toString())
                .countryCode(originalCdr.getCountryCode())
                .partyId(originalCdr.getPartyId())
                .startDateTime(originalCdr.getStartDateTime())
                .endDateTime(originalCdr.getEndDateTime())
                .sessionId(originalCdr.getSessionId())
                .tokenUid(originalCdr.getTokenUid())
                .tokenType(originalCdr.getTokenType())
                .authMethod(originalCdr.getAuthMethod())
                .authorizationReference(originalCdr.getAuthorizationReference())
                .locationId(originalCdr.getLocationId())
                .evseUid(originalCdr.getEvseUid())
                .connectorId(originalCdr.getConnectorId())
                .meterId(originalCdr.getMeterId())
                .currency(originalCdr.getCurrency())
                .totalCost(originalCdr.getTotalCost().negate())
                .totalFixedCost(originalCdr.getTotalFixedCost() != null ? 
                        originalCdr.getTotalFixedCost().negate() : null)
                .totalEnergy(originalCdr.getTotalEnergy().negate())
                .totalEnergyCost(originalCdr.getTotalEnergyCost() != null ? 
                        originalCdr.getTotalEnergyCost().negate() : null)
                .totalTime(originalCdr.getTotalTime())
                .totalTimeCost(originalCdr.getTotalTimeCost() != null ? 
                        originalCdr.getTotalTimeCost().negate() : null)
                .totalParkingTime(originalCdr.getTotalParkingTime())
                .totalParkingCost(originalCdr.getTotalParkingCost() != null ? 
                        originalCdr.getTotalParkingCost().negate() : null)
                .totalReservationCost(originalCdr.getTotalReservationCost() != null ? 
                        originalCdr.getTotalReservationCost().negate() : null)
                .credit(true)
                .creditReferenceId(originalCdrId)
                .remark(remark)
                .lastUpdated(Instant.now())
                .build();
        
        return cdrRepository.save(creditCdr);
    }

    /**
     * Save a CDR directly.
     * Used for testing and data initialization.
     *
     * @param cdr The CDR to save
     * @return The saved CDR
     */
    @Transactional
    public Cdr saveCdr(Cdr cdr) {
        cdr.setLastUpdated(Instant.now());
        return cdrRepository.save(cdr);
    }
}

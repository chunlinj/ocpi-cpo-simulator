package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * OCPI 2.2.1 CDR (Charge Detail Record) entity.
 * Represents a completed charging session record for billing.
 * Requirements: 5.1, 5.3
 */
@Entity
@Table(name = "cdrs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cdr {

    @Id
    @Column(length = 39)
    private String id;

    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(name = "start_date_time", nullable = false)
    private Instant startDateTime;

    @Column(name = "end_date_time", nullable = false)
    private Instant endDateTime;

    @Column(name = "session_id", length = 36)
    private String sessionId;

    @Column(name = "token_uid", length = 36, nullable = false)
    private String tokenUid;

    @Column(name = "token_type", length = 20, nullable = false)
    private String tokenType;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_method", length = 20, nullable = false)
    private AuthMethod authMethod;

    @Column(name = "authorization_reference", length = 36)
    private String authorizationReference;

    @Column(name = "location_id", length = 36, nullable = false)
    private String locationId;

    @Column(name = "evse_uid", length = 36, nullable = false)
    private String evseUid;

    @Column(name = "connector_id", length = 36, nullable = false)
    private String connectorId;

    @Column(name = "meter_id", length = 255)
    private String meterId;

    @Column(length = 3, nullable = false)
    private String currency;

    @Column(name = "total_cost", precision = 10, scale = 4, nullable = false)
    private BigDecimal totalCost;

    @Column(name = "total_fixed_cost", precision = 10, scale = 4)
    private BigDecimal totalFixedCost;

    @Column(name = "total_energy", precision = 10, scale = 4, nullable = false)
    private BigDecimal totalEnergy;

    @Column(name = "total_energy_cost", precision = 10, scale = 4)
    private BigDecimal totalEnergyCost;

    @Column(name = "total_time", precision = 10, scale = 4, nullable = false)
    private BigDecimal totalTime;

    @Column(name = "total_time_cost", precision = 10, scale = 4)
    private BigDecimal totalTimeCost;

    @Column(name = "total_parking_time", precision = 10, scale = 4)
    private BigDecimal totalParkingTime;

    @Column(name = "total_parking_cost", precision = 10, scale = 4)
    private BigDecimal totalParkingCost;

    @Column(name = "total_reservation_cost", precision = 10, scale = 4)
    private BigDecimal totalReservationCost;

    @Column
    @Builder.Default
    private Boolean credit = false;

    @Column(name = "credit_reference_id", length = 39)
    private String creditReferenceId;

    @Column(length = 255)
    private String remark;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;
}

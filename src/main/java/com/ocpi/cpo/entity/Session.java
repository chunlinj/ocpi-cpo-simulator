package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * OCPI 2.2.1 Session entity.
 * Represents a charging session.
 * Requirements: 4.1, 4.4
 */
@Entity
@Table(name = "sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Session {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(name = "start_date_time", nullable = false)
    private Instant startDateTime;

    @Column(name = "end_date_time")
    private Instant endDateTime;

    @Column(precision = 10, scale = 4, nullable = false)
    @Builder.Default
    private BigDecimal kwh = BigDecimal.ZERO;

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

    @Column(name = "total_cost", precision = 10, scale = 4)
    private BigDecimal totalCost;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private SessionStatus status;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;
}

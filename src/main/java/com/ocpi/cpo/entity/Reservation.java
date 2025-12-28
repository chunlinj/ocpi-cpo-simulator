package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * OCPI 2.2.1 Reservation entity.
 * Represents a reservation for an EVSE.
 * Requirements: 6.3
 */
@Entity
@Table(name = "reservations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reservation {

    @Id
    @Column(length = 36)
    private String id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evse_uid")
    private Evse evse;

    @Column(name = "evse_uid", insertable = false, updatable = false)
    private String evseUid;

    @Column(name = "token_uid", length = 36, nullable = false)
    private String tokenUid;

    @Column(name = "expiry_date", nullable = false)
    private Instant expiryDate;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

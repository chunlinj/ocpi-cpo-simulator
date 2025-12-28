package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * CPO Configuration entity.
 * Stores the CPO's own identity information.
 * Requirements: 1.1
 */
@Entity
@Table(name = "cpo_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CpoConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @Column(name = "business_name", length = 100, nullable = false)
    private String businessName;

    @Column(length = 255)
    private String website;

    @Column(name = "logo_url", length = 255)
    private String logoUrl;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

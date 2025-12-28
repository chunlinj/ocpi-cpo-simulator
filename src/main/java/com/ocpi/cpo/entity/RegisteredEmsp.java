package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Registered eMSP entity.
 * Stores information about eMSPs that have registered with this CPO.
 * Requirements: 1.1
 */
@Entity
@Table(name = "registered_emsp", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"country_code", "party_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisteredEmsp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @Column(name = "business_name", length = 100)
    private String businessName;

    @Column(name = "token_a", length = 255)
    private String tokenA;

    @Column(name = "token_c", length = 255, unique = true)
    private String tokenC;

    @Column(name = "emsp_token", length = 255)
    private String emspToken;

    @Column(name = "versions_url", length = 500, nullable = false)
    private String versionsUrl;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private EmspStatus status = EmspStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "emsp", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<EmspEndpoint> endpoints = new ArrayList<>();
}

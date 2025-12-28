package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * OCPI 2.2.1 Location entity.
 * Represents a charging location with one or more EVSEs.
 * Requirements: 3.1, 3.2
 */
@Entity
@Table(name = "locations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Location {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(nullable = false)
    private boolean publish;

    @Column(length = 255)
    private String name;

    @Column(length = 255, nullable = false)
    private String address;

    @Column(length = 100, nullable = false)
    private String city;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(length = 3, nullable = false)
    private String country;

    @Column(precision = 9, scale = 6, nullable = false)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6, nullable = false)
    private BigDecimal longitude;

    @Column(name = "time_zone", length = 50, nullable = false)
    private String timeZone;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    @OneToMany(mappedBy = "location", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Evse> evses = new ArrayList<>();
}

package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * OCPI 2.2.1 EVSE (Electric Vehicle Supply Equipment) entity.
 * Represents a charging point within a location.
 * Requirements: 3.1, 3.2
 */
@Entity
@Table(name = "evses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Evse {

    @Id
    @Column(length = 36)
    private String uid;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

    @Column(name = "evse_id", length = 48)
    private String evseId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private EvseStatus status;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    @OneToMany(mappedBy = "evse", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Connector> connectors = new ArrayList<>();
}

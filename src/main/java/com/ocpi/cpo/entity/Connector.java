package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * OCPI 2.2.1 Connector entity.
 * Represents a physical charging connector on an EVSE.
 * Requirements: 3.1, 3.2
 */
@Entity
@Table(name = "connectors")
@IdClass(ConnectorId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Connector {

    @Id
    @Column(length = 36)
    private String id;

    @Id
    @Column(name = "evse_uid", length = 36)
    private String evseUid;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evse_uid", insertable = false, updatable = false)
    private Evse evse;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private ConnectorStandard standard;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private ConnectorFormat format;

    @Enumerated(EnumType.STRING)
    @Column(name = "power_type", length = 10, nullable = false)
    private PowerType powerType;

    @Column(name = "max_voltage", nullable = false)
    private Integer maxVoltage;

    @Column(name = "max_amperage", nullable = false)
    private Integer maxAmperage;

    @Column(name = "max_electric_power")
    private Integer maxElectricPower;

    /**
     * List of tariff IDs applicable to this connector.
     * Per OCPI 2.2.1, tariffs are defined at CPO level and referenced by connectors.
     */
    @JsonProperty("tariff_ids")
    @ElementCollection
    @CollectionTable(name = "connector_tariffs", 
                     joinColumns = {
                         @JoinColumn(name = "connector_id", referencedColumnName = "id"),
                         @JoinColumn(name = "evse_uid", referencedColumnName = "evse_uid")
                     })
    @Column(name = "tariff_id")
    @Builder.Default
    private List<String> tariffIds = new ArrayList<>();

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;
}

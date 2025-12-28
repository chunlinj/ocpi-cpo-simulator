package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * OCPI 2.2.1 Tariff entity.
 * Represents a tariff with pricing information for charging.
 * Requirements: 5.5.1
 */
@Entity
@Table(name = "tariffs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tariff {

    @Id
    @Column(length = 36)
    private String id;

    @JsonProperty("country_code")
    @Column(name = "country_code", length = 2, nullable = false)
    private String countryCode;

    @JsonProperty("party_id")
    @Column(name = "party_id", length = 3, nullable = false)
    private String partyId;

    @Column(length = 3, nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TariffType type;

    @JsonProperty("tariff_alt_url")
    @Column(name = "tariff_alt_url", length = 500)
    private String tariffAltUrl;

    @JsonProperty("min_price")
    @Column(name = "min_price", precision = 10, scale = 4)
    private BigDecimal minPrice;

    @JsonProperty("max_price")
    @Column(name = "max_price", precision = 10, scale = 4)
    private BigDecimal maxPrice;

    @JsonProperty("start_date_time")
    @Column(name = "start_date_time")
    private Instant startDateTime;

    @JsonProperty("end_date_time")
    @Column(name = "end_date_time")
    private Instant endDateTime;

    @JsonProperty("last_updated")
    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    @OneToMany(mappedBy = "tariff", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("elementOrder ASC")
    @Builder.Default
    private List<TariffElement> elements = new ArrayList<>();

    /**
     * Helper method to add a tariff element and maintain bidirectional relationship.
     */
    public void addElement(TariffElement element) {
        elements.add(element);
        element.setTariff(this);
        element.setElementOrder(elements.size());
    }
}

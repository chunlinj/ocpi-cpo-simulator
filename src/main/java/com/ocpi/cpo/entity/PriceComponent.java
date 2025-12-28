package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * OCPI 2.2.1 PriceComponent entity.
 * Represents a price component within a tariff element.
 * Requirements: 5.5.1
 */
@Entity
@Table(name = "price_components")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PriceComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JsonIgnore
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tariff_element_id")
    @JsonIgnore
    private TariffElement tariffElement;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private TariffDimensionType type;

    @Column(precision = 10, scale = 4, nullable = false)
    private BigDecimal price;

    @Column(precision = 5, scale = 2)
    private BigDecimal vat;

    @JsonProperty("step_size")
    @Column(name = "step_size", nullable = false)
    @Builder.Default
    private Integer stepSize = 1;
}

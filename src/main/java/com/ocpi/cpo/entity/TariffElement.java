package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OCPI 2.2.1 TariffElement entity.
 * Represents a tariff element containing price components.
 * Requirements: 5.5.1
 */
@Entity
@Table(name = "tariff_elements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TariffElement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JsonIgnore
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tariff_id")
    @JsonIgnore
    private Tariff tariff;

    @Column(name = "element_order", nullable = false)
    @JsonIgnore
    private Integer elementOrder;

    @JsonProperty("price_components")
    @OneToMany(mappedBy = "tariffElement", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Builder.Default
    private List<PriceComponent> priceComponents = new ArrayList<>();

    /**
     * Helper method to add a price component and maintain bidirectional relationship.
     */
    public void addPriceComponent(PriceComponent priceComponent) {
        priceComponents.add(priceComponent);
        priceComponent.setTariffElement(this);
    }
}

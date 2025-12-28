package com.ocpi.cpo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * eMSP Endpoint entity.
 * Stores module endpoints for a registered eMSP.
 * Requirements: 1.1
 */
@Entity
@Table(name = "emsp_endpoints", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"emsp_id", "module_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmspEndpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "emsp_id")
    private RegisteredEmsp emsp;

    @Column(name = "module_id", length = 50, nullable = false)
    private String moduleId;

    @Column(length = 500, nullable = false)
    private String url;
}

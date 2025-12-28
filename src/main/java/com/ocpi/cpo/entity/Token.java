package com.ocpi.cpo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * OCPI 2.2.1 Token entity.
 * Represents a user's charging token for authorization.
 * Requirements: 7.1
 */
@Entity
@Table(name = "tokens")
@IdClass(TokenId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Token {

    @Id
    @Column(name = "country_code", length = 2)
    private String countryCode;

    @Id
    @Column(name = "party_id", length = 3)
    private String partyId;

    @Id
    @Column(length = 36)
    private String uid;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private TokenType type;

    @Column(name = "contract_id", length = 36, nullable = false)
    private String contractId;

    @Column(length = 64, nullable = false)
    private String issuer;

    @Column(nullable = false)
    private boolean valid;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private WhitelistType whitelist;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;
}

package com.ocpi.cpo.entity;

import lombok.*;

import java.io.Serializable;

/**
 * Composite primary key for Token entity.
 * Consists of country_code, party_id, and uid.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class TokenId implements Serializable {
    
    private String countryCode;
    private String partyId;
    private String uid;
}

package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ocpi.cpo.entity.TokenType;
import com.ocpi.cpo.entity.WhitelistType;
import lombok.*;

/**
 * OCPI 2.2.1 Token PATCH request object.
 * Contains fields that can be updated via PATCH.
 * Requirements: 7.2
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TokenPatch {

    /**
     * Token type.
     */
    private TokenType type;

    /**
     * Contract ID.
     */
    @JsonProperty("contract_id")
    private String contractId;

    /**
     * Issuer of the token.
     */
    private String issuer;

    /**
     * Whether the token is valid.
     */
    private Boolean valid;

    /**
     * Whitelist type.
     */
    private WhitelistType whitelist;
}

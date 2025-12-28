package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.AuthorizationInfo;
import com.ocpi.cpo.dto.LocationReferences;
import com.ocpi.cpo.dto.TokenPatch;
import com.ocpi.cpo.entity.Token;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.TokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for managing OCPI Tokens.
 * Handles token storage, retrieval, updates, and authorization.
 * Requirements: 7.1, 7.2, 7.3, 7.4, 7.5
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TokensService {

    private final TokenRepository tokenRepository;

    /**
     * Get a token by its composite key.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @return Optional containing the token if found
     */
    @Transactional(readOnly = true)
    public Optional<Token> getToken(String countryCode, String partyId, String tokenUid) {
        log.debug("Getting token: {}/{}/{}", countryCode, partyId, tokenUid);
        return tokenRepository.findByCountryCodeAndPartyIdAndUid(countryCode, partyId, tokenUid);
    }

    /**
     * Store or update a token (PUT).
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @param token The token to store
     * @return The stored token
     */
    @Transactional
    public Token putToken(String countryCode, String partyId, String tokenUid, Token token) {
        log.info("Storing token: {}/{}/{}", countryCode, partyId, tokenUid);
        
        // Ensure the token has the correct key values
        token.setCountryCode(countryCode);
        token.setPartyId(partyId);
        token.setUid(tokenUid);
        token.setLastUpdated(Instant.now());
        
        return tokenRepository.save(token);
    }

    /**
     * Partially update a token (PATCH).
     * Requirements: 7.2
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @param patch The fields to update
     * @return The updated token
     * @throws OcpiClientException if token not found
     */
    @Transactional
    public Token patchToken(String countryCode, String partyId, String tokenUid, TokenPatch patch) {
        log.info("Patching token: {}/{}/{}", countryCode, partyId, tokenUid);
        
        Token token = tokenRepository.findByCountryCodeAndPartyIdAndUid(countryCode, partyId, tokenUid)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Token %s/%s/%s not found", countryCode, partyId, tokenUid), 2003));
        
        // Apply patch fields if present
        if (patch.getType() != null) {
            token.setType(patch.getType());
        }
        if (patch.getContractId() != null) {
            token.setContractId(patch.getContractId());
        }
        if (patch.getIssuer() != null) {
            token.setIssuer(patch.getIssuer());
        }
        if (patch.getValid() != null) {
            token.setValid(patch.getValid());
        }
        if (patch.getWhitelist() != null) {
            token.setWhitelist(patch.getWhitelist());
        }
        
        token.setLastUpdated(Instant.now());
        
        return tokenRepository.save(token);
    }

    /**
     * Authorize a token for charging.
     * Requirements: 7.3, 7.4, 7.5
     *
     * @param tokenUid The token UID
     * @param locationRefs Optional location references
     * @return Authorization info with allowed status
     */
    @Transactional(readOnly = true)
    public AuthorizationInfo authorize(String tokenUid, LocationReferences locationRefs) {
        log.info("Authorizing token: {}", tokenUid);
        
        Optional<Token> tokenOpt = tokenRepository.findByUid(tokenUid);
        
        if (tokenOpt.isEmpty()) {
            log.warn("Token not found: {}", tokenUid);
            return buildAuthorizationResponse(null, AuthorizationInfo.AllowedType.NOT_ALLOWED, 
                    "Token not found in local cache");
        }
        
        Token token = tokenOpt.get();
        
        // Check token validity
        AuthorizationInfo.AllowedType allowedType = determineAllowedType(token);
        String message = getAllowedTypeMessage(allowedType);
        
        log.info("Token {} authorization result: {}", tokenUid, allowedType);
        
        return buildAuthorizationResponse(token, allowedType, message);
    }

    /**
     * Determine the allowed type based on token state.
     * Requirements: 7.4, 7.5
     *
     * @param token The token to check
     * @return The allowed type
     */
    private AuthorizationInfo.AllowedType determineAllowedType(Token token) {
        if (token.isValid()) {
            return AuthorizationInfo.AllowedType.ALLOWED;
        }
        
        // For invalid tokens, we return BLOCKED as the default rejection status
        // In a real implementation, we might have more specific states
        // (EXPIRED, NO_CREDIT) based on additional token metadata
        return AuthorizationInfo.AllowedType.BLOCKED;
    }

    /**
     * Get a human-readable message for the allowed type.
     */
    private String getAllowedTypeMessage(AuthorizationInfo.AllowedType allowedType) {
        return switch (allowedType) {
            case ALLOWED -> "Token is valid for charging";
            case BLOCKED -> "Token is blocked";
            case EXPIRED -> "Token has expired";
            case NO_CREDIT -> "Insufficient credit";
            case NOT_ALLOWED -> "Token is not allowed";
        };
    }

    /**
     * Build an authorization response.
     */
    private AuthorizationInfo buildAuthorizationResponse(Token token, 
            AuthorizationInfo.AllowedType allowedType, String message) {
        
        AuthorizationInfo.AuthorizationInfoBuilder builder = AuthorizationInfo.builder()
                .allowed(allowedType)
                .info(AuthorizationInfo.DisplayText.builder()
                        .language("en")
                        .text(message)
                        .build());
        
        if (token != null) {
            builder.token(AuthorizationInfo.TokenInfo.builder()
                    .uid(token.getUid())
                    .type(token.getType().name())
                    .contractId(token.getContractId())
                    .build());
            
            // Generate authorization reference for tracking
            if (allowedType == AuthorizationInfo.AllowedType.ALLOWED) {
                builder.authorizationReference(UUID.randomUUID().toString());
            }
        }
        
        return builder.build();
    }
}

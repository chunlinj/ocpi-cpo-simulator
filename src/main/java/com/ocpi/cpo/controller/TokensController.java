package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.AuthorizationInfo;
import com.ocpi.cpo.dto.LocationReferences;
import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.dto.TokenPatch;
import com.ocpi.cpo.entity.Token;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.service.TokensService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * OCPI Tokens Controller.
 * Provides endpoints for token management and authorization.
 * Requirements: 7.1, 7.2, 7.3
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/tokens")
@RequiredArgsConstructor
@Slf4j
public class TokensController {

    private final TokensService tokensService;

    /**
     * GET /ocpi/2.2.1/cpo/tokens/{country_code}/{party_id}/{token_uid}
     * Retrieve a token from the local cache.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @return The token if found
     */
    @GetMapping("/{country_code}/{party_id}/{token_uid}")
    public ResponseEntity<OcpiResponse<Token>> getToken(
            @PathVariable("country_code") String countryCode,
            @PathVariable("party_id") String partyId,
            @PathVariable("token_uid") String tokenUid) {
        
        log.debug("GET /ocpi/2.2.1/cpo/tokens/{}/{}/{}", countryCode, partyId, tokenUid);
        
        Token token = tokensService.getToken(countryCode, partyId, tokenUid)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Token %s/%s/%s not found", countryCode, partyId, tokenUid), 2003));
        
        return ResponseEntity.ok(OcpiResponse.success(token));
    }

    /**
     * PUT /ocpi/2.2.1/cpo/tokens/{country_code}/{party_id}/{token_uid}
     * Store or update a token in the local cache.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @param token The token to store
     * @return The stored token
     */
    @PutMapping("/{country_code}/{party_id}/{token_uid}")
    public ResponseEntity<OcpiResponse<Token>> putToken(
            @PathVariable("country_code") String countryCode,
            @PathVariable("party_id") String partyId,
            @PathVariable("token_uid") String tokenUid,
            @RequestBody Token token) {
        
        log.debug("PUT /ocpi/2.2.1/cpo/tokens/{}/{}/{}", countryCode, partyId, tokenUid);
        
        Token savedToken = tokensService.putToken(countryCode, partyId, tokenUid, token);
        
        return ResponseEntity.ok(OcpiResponse.success(savedToken));
    }

    /**
     * PATCH /ocpi/2.2.1/cpo/tokens/{country_code}/{party_id}/{token_uid}
     * Partially update a token in the local cache.
     * Requirements: 7.2
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param tokenUid The token UID
     * @param patch The fields to update
     * @return The updated token
     */
    @PatchMapping("/{country_code}/{party_id}/{token_uid}")
    public ResponseEntity<OcpiResponse<Token>> patchToken(
            @PathVariable("country_code") String countryCode,
            @PathVariable("party_id") String partyId,
            @PathVariable("token_uid") String tokenUid,
            @RequestBody TokenPatch patch) {
        
        log.debug("PATCH /ocpi/2.2.1/cpo/tokens/{}/{}/{}", countryCode, partyId, tokenUid);
        
        Token updatedToken = tokensService.patchToken(countryCode, partyId, tokenUid, patch);
        
        return ResponseEntity.ok(OcpiResponse.success(updatedToken));
    }

    /**
     * POST /ocpi/2.2.1/cpo/tokens/{token_uid}/authorize
     * Authorize a token for charging.
     * Requirements: 7.3, 7.4, 7.5
     *
     * @param tokenUid The token UID
     * @param locationRefs Optional location references
     * @return Authorization info with allowed status
     */
    @PostMapping("/{token_uid}/authorize")
    public ResponseEntity<OcpiResponse<AuthorizationInfo>> authorize(
            @PathVariable("token_uid") String tokenUid,
            @RequestBody(required = false) LocationReferences locationRefs) {
        
        log.debug("POST /ocpi/2.2.1/cpo/tokens/{}/authorize", tokenUid);
        
        AuthorizationInfo authInfo = tokensService.authorize(tokenUid, locationRefs);
        
        return ResponseEntity.ok(OcpiResponse.success(authInfo));
    }
}

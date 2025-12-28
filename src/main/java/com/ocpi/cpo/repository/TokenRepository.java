package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Token;
import com.ocpi.cpo.entity.TokenId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Token entities.
 * Uses composite primary key (country_code, party_id, uid).
 * Requirements: 7.1
 */
@Repository
public interface TokenRepository extends JpaRepository<Token, TokenId> {

    /**
     * Find a token by its composite key components.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param uid The token UID
     * @return Optional containing the token if found
     */
    Optional<Token> findByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid);

    /**
     * Find a token by UID only (for authorization).
     * Requirements: 7.3
     *
     * @param uid The token UID
     * @return Optional containing the token if found
     */
    Optional<Token> findByUid(String uid);

    /**
     * Check if a token exists by its composite key components.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param uid The token UID
     * @return true if the token exists
     */
    boolean existsByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid);

    /**
     * Delete a token by its composite key components.
     * Requirements: 7.1
     *
     * @param countryCode The country code
     * @param partyId The party ID
     * @param uid The token UID
     */
    void deleteByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid);
}

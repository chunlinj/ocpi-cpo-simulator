package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.RegisteredEmsp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for RegisteredEmsp entities.
 * Requirements: 1.1, 1.2
 */
@Repository
public interface RegisteredEmspRepository extends JpaRepository<RegisteredEmsp, UUID> {

    /**
     * Find eMSP by token_c (the token eMSP uses to call CPO).
     */
    Optional<RegisteredEmsp> findByTokenC(String tokenC);

    /**
     * Find eMSP by token_a (initial registration token).
     */
    Optional<RegisteredEmsp> findByTokenA(String tokenA);

    /**
     * Find eMSP by country code and party ID.
     */
    Optional<RegisteredEmsp> findByCountryCodeAndPartyId(String countryCode, String partyId);

    /**
     * Check if token_c exists.
     */
    boolean existsByTokenC(String tokenC);

    /**
     * Check if token_a exists.
     */
    boolean existsByTokenA(String tokenA);
}

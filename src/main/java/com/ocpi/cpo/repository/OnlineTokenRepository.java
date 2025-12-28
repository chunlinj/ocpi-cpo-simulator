package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.OnlineToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for OnlineToken entities.
 */
@Repository
public interface OnlineTokenRepository extends JpaRepository<OnlineToken, UUID> {

    /**
     * Find an online token by its token value.
     */
    Optional<OnlineToken> findByToken(String token);

    /**
     * Check if a token exists and is not used.
     */
    boolean existsByTokenAndUsedFalse(String token);
}

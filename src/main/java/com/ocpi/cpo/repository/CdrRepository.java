package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Cdr;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/**
 * Repository for CDR (Charge Detail Record) entities.
 * Provides pagination and date filtering capabilities.
 * Requirements: 5.3
 */
@Repository
public interface CdrRepository extends JpaRepository<Cdr, String> {

    /**
     * Find all CDRs with pagination.
     * Requirements: 5.3
     */
    Page<Cdr> findAll(Pageable pageable);

    /**
     * Find CDRs modified after a specific timestamp with pagination.
     * Requirements: 5.3
     */
    @Query("SELECT c FROM Cdr c WHERE c.lastUpdated >= :dateFrom")
    Page<Cdr> findByLastUpdatedGreaterThanEqual(
            @Param("dateFrom") Instant dateFrom,
            Pageable pageable);

    /**
     * Count CDRs modified after a specific timestamp.
     * Requirements: 5.3
     */
    long countByLastUpdatedGreaterThanEqual(Instant dateFrom);

    /**
     * Find CDR by session ID.
     * Requirements: 5.1
     */
    Cdr findBySessionId(String sessionId);
}

package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Session;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/**
 * Repository for Session entities.
 * Provides pagination and date filtering capabilities.
 * Requirements: 4.4
 */
@Repository
public interface SessionRepository extends JpaRepository<Session, String> {

    /**
     * Find all sessions with pagination.
     * Requirements: 4.4
     */
    Page<Session> findAll(Pageable pageable);

    /**
     * Find sessions modified after a specific timestamp with pagination.
     * Requirements: 4.4
     */
    @Query("SELECT s FROM Session s WHERE s.lastUpdated >= :dateFrom")
    Page<Session> findByLastUpdatedGreaterThanEqual(
            @Param("dateFrom") Instant dateFrom,
            Pageable pageable);

    /**
     * Count sessions modified after a specific timestamp.
     * Requirements: 4.4
     */
    long countByLastUpdatedGreaterThanEqual(Instant dateFrom);
}

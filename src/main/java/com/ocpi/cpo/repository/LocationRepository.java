package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Location;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/**
 * Repository for Location entities.
 * Provides pagination and date filtering capabilities.
 * Requirements: 3.1, 3.4
 */
@Repository
public interface LocationRepository extends JpaRepository<Location, String> {

    /**
     * Find all locations with pagination.
     * Requirements: 3.1
     */
    Page<Location> findAll(Pageable pageable);

    /**
     * Find locations modified after a specific timestamp with pagination.
     * Requirements: 3.4
     */
    @Query("SELECT l FROM Location l WHERE l.lastUpdated >= :dateFrom")
    Page<Location> findByLastUpdatedGreaterThanEqual(
            @Param("dateFrom") Instant dateFrom, 
            Pageable pageable);

    /**
     * Count locations modified after a specific timestamp.
     * Requirements: 3.4
     */
    long countByLastUpdatedGreaterThanEqual(Instant dateFrom);
}

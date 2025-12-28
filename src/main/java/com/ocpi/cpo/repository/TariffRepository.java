package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Tariff;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/**
 * Repository for Tariff entities.
 * Provides pagination and date filtering capabilities.
 * Requirements: 5.5.1
 */
@Repository
public interface TariffRepository extends JpaRepository<Tariff, String> {

    /**
     * Find all tariffs with pagination.
     * Requirements: 5.5.1
     */
    Page<Tariff> findAll(Pageable pageable);

    /**
     * Find tariffs modified after a specific timestamp with pagination.
     * Requirements: 5.5.1
     */
    @Query("SELECT t FROM Tariff t WHERE t.lastUpdated >= :dateFrom")
    Page<Tariff> findByLastUpdatedGreaterThanEqual(
            @Param("dateFrom") Instant dateFrom,
            Pageable pageable);

    /**
     * Count tariffs modified after a specific timestamp.
     * Requirements: 5.5.1
     */
    long countByLastUpdatedGreaterThanEqual(Instant dateFrom);
}

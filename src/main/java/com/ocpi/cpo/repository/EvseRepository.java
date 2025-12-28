package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Evse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for EVSE entities.
 * Requirements: 3.1, 3.2
 */
@Repository
public interface EvseRepository extends JpaRepository<Evse, String> {

    /**
     * Find EVSE by uid and location id.
     * Requirements: 3.2
     */
    @Query("SELECT e FROM Evse e WHERE e.uid = :evseUid AND e.location.id = :locationId")
    Optional<Evse> findByUidAndLocationId(
            @Param("evseUid") String evseUid, 
            @Param("locationId") String locationId);
}

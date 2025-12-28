package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Connector;
import com.ocpi.cpo.entity.ConnectorId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Connector entities.
 * Requirements: 3.1, 3.2
 */
@Repository
public interface ConnectorRepository extends JpaRepository<Connector, ConnectorId> {

    /**
     * Find connector by id, evse uid, and location id.
     * Requirements: 3.2
     */
    @Query("SELECT c FROM Connector c WHERE c.id = :connectorId AND c.evseUid = :evseUid " +
           "AND c.evse.location.id = :locationId")
    Optional<Connector> findByIdAndEvseUidAndLocationId(
            @Param("connectorId") String connectorId,
            @Param("evseUid") String evseUid,
            @Param("locationId") String locationId);
}

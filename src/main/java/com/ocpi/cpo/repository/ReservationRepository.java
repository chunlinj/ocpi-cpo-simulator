package com.ocpi.cpo.repository;

import com.ocpi.cpo.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Reservation entities.
 * Requirements: 6.3, 6.4
 */
@Repository
public interface ReservationRepository extends JpaRepository<Reservation, String> {

    /**
     * Find a reservation by EVSE UID.
     * Requirements: 6.3, 6.4
     */
    Optional<Reservation> findByEvseUid(String evseUid);

    /**
     * Find a reservation by ID and EVSE UID.
     * Requirements: 6.4
     */
    @Query("SELECT r FROM Reservation r WHERE r.id = :reservationId AND r.evseUid = :evseUid")
    Optional<Reservation> findByIdAndEvseUid(
            @Param("reservationId") String reservationId,
            @Param("evseUid") String evseUid);

    /**
     * Delete all reservations for an EVSE.
     * Requirements: 6.4
     */
    void deleteByEvseUid(String evseUid);
}

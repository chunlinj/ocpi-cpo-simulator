package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.*;
import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.EvseRepository;
import com.ocpi.cpo.repository.ReservationRepository;
import com.ocpi.cpo.repository.SessionRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.StringLength;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;

/**
 * Property-based tests for Reservation State Consistency.
 * 
 * **Feature: ocpi-cpo-simulator, Property 10: Reservation State Consistency**
 * **Validates: Requirements 6.3, 6.4**
 * 
 * For any EVSE, after a successful RESERVE_NOW command the EVSE status SHALL be RESERVED,
 * and after CANCEL_RESERVATION the status SHALL return to AVAILABLE.
 */
class ReservationStateConsistencyProperties {

    /**
     * Property: After successful RESERVE_NOW, EVSE status is RESERVED.
     * Validates: Requirements 6.3
     */
    @Property(tries = 100)
    void afterSuccessfulReserveNowEvseStatusIsReserved(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE in AVAILABLE status
        Evse evse = createEvse(evseUid, EvseStatus.AVAILABLE);
        evseRepo.save(evse);
        
        // Create RESERVE_NOW command
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid(tokenUid)
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(reservationId)
                .locationId(locationId)
                .evseUid(evseUid)
                .build();
        
        // Execute command
        CommandResponse response = service.reserveNow(command);
        
        // Verify: command was accepted
        assert response.getResult() == CommandResponse.CommandResponseType.ACCEPTED :
            "RESERVE_NOW should be accepted for AVAILABLE EVSE";
        
        // Verify: EVSE status is now RESERVED
        Evse updatedEvse = evseRepo.findById(evseUid).orElseThrow();
        assert updatedEvse.getStatus() == EvseStatus.RESERVED :
            "EVSE status should be RESERVED after successful RESERVE_NOW";
        
        // Verify: reservation was created
        Optional<Reservation> reservation = reservationRepo.findById(reservationId);
        assert reservation.isPresent() :
            "Reservation should be created after successful RESERVE_NOW";
        assert reservation.get().getEvseUid().equals(evseUid) :
            "Reservation should reference the correct EVSE";
    }

    /**
     * Property: After CANCEL_RESERVATION, EVSE status returns to AVAILABLE.
     * Validates: Requirements 6.4
     */
    @Property(tries = 100)
    void afterCancelReservationEvseStatusIsAvailable(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE in AVAILABLE status
        Evse evse = createEvse(evseUid, EvseStatus.AVAILABLE);
        evseRepo.save(evse);
        
        // First, create a reservation
        ReserveNowCommand reserveCommand = ReserveNowCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid(tokenUid)
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(reservationId)
                .locationId(locationId)
                .evseUid(evseUid)
                .build();
        
        CommandResponse reserveResponse = service.reserveNow(reserveCommand);
        assert reserveResponse.getResult() == CommandResponse.CommandResponseType.ACCEPTED :
            "RESERVE_NOW should be accepted";
        
        // Verify EVSE is RESERVED
        Evse reservedEvse = evseRepo.findById(evseUid).orElseThrow();
        assert reservedEvse.getStatus() == EvseStatus.RESERVED :
            "EVSE should be RESERVED after RESERVE_NOW";
        
        // Now cancel the reservation
        CancelReservationCommand cancelCommand = CancelReservationCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .reservationId(reservationId)
                .build();
        
        CommandResponse cancelResponse = service.cancelReservation(cancelCommand);
        
        // Verify: cancellation was successful
        assert cancelResponse.getResult() == CommandResponse.CommandResponseType.CANCELED_RESERVATION :
            "CANCEL_RESERVATION should return CANCELED_RESERVATION";
        
        // Verify: EVSE status is now AVAILABLE
        Evse availableEvse = evseRepo.findById(evseUid).orElseThrow();
        assert availableEvse.getStatus() == EvseStatus.AVAILABLE :
            "EVSE status should be AVAILABLE after CANCEL_RESERVATION";
        
        // Verify: reservation was deleted
        Optional<Reservation> reservation = reservationRepo.findById(reservationId);
        assert reservation.isEmpty() :
            "Reservation should be deleted after CANCEL_RESERVATION";
    }

    /**
     * Property: RESERVE_NOW fails for non-AVAILABLE EVSE.
     * Validates: Requirements 6.3
     */
    @Property(tries = 100)
    void reserveNowFailsForNonAvailableEvse(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid,
            @ForAll("nonAvailableStatuses") EvseStatus initialStatus) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE in non-AVAILABLE status
        Evse evse = createEvse(evseUid, initialStatus);
        evseRepo.save(evse);
        
        // Create RESERVE_NOW command
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid(tokenUid)
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(reservationId)
                .locationId(locationId)
                .evseUid(evseUid)
                .build();
        
        // Execute command
        CommandResponse response = service.reserveNow(command);
        
        // Verify: command was rejected
        assert response.getResult() != CommandResponse.CommandResponseType.ACCEPTED :
            "RESERVE_NOW should be rejected for non-AVAILABLE EVSE";
        
        // Verify: EVSE status unchanged
        Evse unchangedEvse = evseRepo.findById(evseUid).orElseThrow();
        assert unchangedEvse.getStatus() == initialStatus :
            "EVSE status should remain unchanged after rejected RESERVE_NOW";
        
        // Verify: no reservation was created
        Optional<Reservation> reservation = reservationRepo.findById(reservationId);
        assert reservation.isEmpty() :
            "No reservation should be created after rejected RESERVE_NOW";
    }

    /**
     * Property: CANCEL_RESERVATION for unknown reservation returns UNKNOWN_RESERVATION.
     * Validates: Requirements 6.4
     */
    @Property(tries = 100)
    void cancelUnknownReservationReturnsUnknownReservation(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create CANCEL_RESERVATION command for non-existent reservation
        CancelReservationCommand command = CancelReservationCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .reservationId(reservationId)
                .build();
        
        // Execute command
        CommandResponse response = service.cancelReservation(command);
        
        // Verify: returns UNKNOWN_RESERVATION
        assert response.getResult() == CommandResponse.CommandResponseType.UNKNOWN_RESERVATION :
            "CANCEL_RESERVATION for unknown reservation should return UNKNOWN_RESERVATION";
    }

    /**
     * Property: Round-trip reservation (reserve then cancel) restores original state.
     * Validates: Requirements 6.3, 6.4
     */
    @Property(tries = 100)
    void roundTripReservationRestoresOriginalState(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE in AVAILABLE status
        Evse evse = createEvse(evseUid, EvseStatus.AVAILABLE);
        evseRepo.save(evse);
        
        // Record initial state
        EvseStatus initialStatus = evse.getStatus();
        int initialReservationCount = reservationRepo.findAll().size();
        
        // Reserve
        ReserveNowCommand reserveCommand = ReserveNowCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid(tokenUid)
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(reservationId)
                .locationId(locationId)
                .evseUid(evseUid)
                .build();
        
        service.reserveNow(reserveCommand);
        
        // Cancel
        CancelReservationCommand cancelCommand = CancelReservationCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .reservationId(reservationId)
                .build();
        
        service.cancelReservation(cancelCommand);
        
        // Verify: EVSE status is back to original
        Evse finalEvse = evseRepo.findById(evseUid).orElseThrow();
        assert finalEvse.getStatus() == initialStatus :
            "EVSE status should return to original after reserve-cancel round trip";
        
        // Verify: reservation count is back to original
        int finalReservationCount = reservationRepo.findAll().size();
        assert finalReservationCount == initialReservationCount :
            "Reservation count should return to original after reserve-cancel round trip";
    }

    // ========== Providers ==========

    @Provide
    Arbitrary<EvseStatus> nonAvailableStatuses() {
        return Arbitraries.of(
                EvseStatus.CHARGING,
                EvseStatus.RESERVED,
                EvseStatus.INOPERATIVE,
                EvseStatus.OUTOFORDER,
                EvseStatus.BLOCKED
        );
    }

    // ========== Helper methods ==========

    private Evse createEvse(String evseUid, EvseStatus status) {
        return Evse.builder()
                .uid(evseUid)
                .evseId("EVSE-" + evseUid)
                .status(status)
                .lastUpdated(Instant.now())
                .connectors(new ArrayList<>())
                .build();
    }

    // ========== In-memory repository implementations ==========

    static class InMemoryEvseRepository implements EvseRepository {
        private final Map<String, Evse> storage = new HashMap<>();

        @Override
        public Optional<Evse> findByUidAndLocationId(String evseUid, String locationId) {
            return Optional.ofNullable(storage.get(evseUid))
                    .filter(e -> e.getLocation() != null && 
                            locationId.equals(e.getLocation().getId()));
        }

        @Override
        public <S extends Evse> S save(S entity) {
            storage.put(entity.getUid(), entity);
            return entity;
        }

        @Override
        public Optional<Evse> findById(String id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override public <S extends Evse> List<S> saveAll(Iterable<S> entities) {
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Evse> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Evse> findAllById(Iterable<String> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(String id) { storage.remove(id); }
        @Override public void delete(Evse entity) { storage.remove(entity.getUid()); }
        @Override public void deleteAllById(Iterable<? extends String> ids) {}
        @Override public void deleteAll(Iterable<? extends Evse> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public boolean existsById(String id) { return storage.containsKey(id); }
        @Override public void flush() {}
        @Override public <S extends Evse> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends Evse> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<Evse> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<String> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Evse getOne(String id) { return storage.get(id); }
        @Override public Evse getById(String id) { return storage.get(id); }
        @Override public Evse getReferenceById(String id) { return storage.get(id); }
        @Override public <S extends Evse> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Evse> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Evse> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Evse> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends Evse> long count(Example<S> example) { return 0; }
        @Override public <S extends Evse> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Evse, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Evse> findAll(Sort sort) { return List.of(); }
        @Override public Page<Evse> findAll(Pageable pageable) { return Page.empty(); }
    }

    static class InMemorySessionRepository implements SessionRepository {
        private final Map<String, Session> storage = new HashMap<>();

        @Override
        public Page<Session> findByLastUpdatedGreaterThanEqual(Instant dateFrom, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public long countByLastUpdatedGreaterThanEqual(Instant dateFrom) {
            return 0;
        }

        @Override
        public <S extends Session> S save(S entity) {
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<Session> findById(String id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override public <S extends Session> List<S> saveAll(Iterable<S> entities) {
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Session> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Session> findAllById(Iterable<String> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(String id) { storage.remove(id); }
        @Override public void delete(Session entity) { storage.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends String> ids) {}
        @Override public void deleteAll(Iterable<? extends Session> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public boolean existsById(String id) { return storage.containsKey(id); }
        @Override public void flush() {}
        @Override public <S extends Session> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends Session> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<Session> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<String> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Session getOne(String id) { return storage.get(id); }
        @Override public Session getById(String id) { return storage.get(id); }
        @Override public Session getReferenceById(String id) { return storage.get(id); }
        @Override public <S extends Session> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Session> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Session> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Session> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends Session> long count(Example<S> example) { return 0; }
        @Override public <S extends Session> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Session, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Session> findAll(Sort sort) { return List.of(); }
        @Override public Page<Session> findAll(Pageable pageable) { return Page.empty(); }
    }

    static class InMemoryReservationRepository implements ReservationRepository {
        private final Map<String, Reservation> storage = new HashMap<>();

        @Override
        public Optional<Reservation> findByEvseUid(String evseUid) {
            return storage.values().stream()
                    .filter(r -> evseUid.equals(r.getEvseUid()))
                    .findFirst();
        }

        @Override
        public Optional<Reservation> findByIdAndEvseUid(String reservationId, String evseUid) {
            return Optional.ofNullable(storage.get(reservationId))
                    .filter(r -> evseUid.equals(r.getEvseUid()));
        }

        @Override
        public void deleteByEvseUid(String evseUid) {
            storage.entrySet().removeIf(e -> evseUid.equals(e.getValue().getEvseUid()));
        }

        @Override
        public <S extends Reservation> S save(S entity) {
            // Set evseUid from evse if available
            if (entity.getEvse() != null && entity.getEvseUid() == null) {
                entity.setEvseUid(entity.getEvse().getUid());
            }
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<Reservation> findById(String id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public void delete(Reservation entity) {
            storage.remove(entity.getId());
        }

        @Override public <S extends Reservation> List<S> saveAll(Iterable<S> entities) {
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Reservation> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Reservation> findAllById(Iterable<String> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(String id) { storage.remove(id); }
        @Override public void deleteAllById(Iterable<? extends String> ids) {}
        @Override public void deleteAll(Iterable<? extends Reservation> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public boolean existsById(String id) { return storage.containsKey(id); }
        @Override public void flush() {}
        @Override public <S extends Reservation> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends Reservation> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<Reservation> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<String> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Reservation getOne(String id) { return storage.get(id); }
        @Override public Reservation getById(String id) { return storage.get(id); }
        @Override public Reservation getReferenceById(String id) { return storage.get(id); }
        @Override public <S extends Reservation> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Reservation> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Reservation> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Reservation> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends Reservation> long count(Example<S> example) { return 0; }
        @Override public <S extends Reservation> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Reservation, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Reservation> findAll(Sort sort) { return List.of(); }
        @Override public Page<Reservation> findAll(Pageable pageable) { return Page.empty(); }
    }
}

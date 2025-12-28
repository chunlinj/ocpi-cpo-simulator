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
 * Property-based tests for Command Response Immediacy.
 * 
 * **Feature: ocpi-cpo-simulator, Property 9: Command Response Immediacy**
 * **Validates: Requirements 6.6**
 * 
 * For any command request, the system SHALL respond synchronously with either
 * ACCEPTED or REJECTED status within the timeout period.
 */
class CommandResponseImmediacyProperties {

    /**
     * Property: START_SESSION command always returns a response synchronously.
     * Validates: Requirements 6.6
     */
    @Property(tries = 100)
    void startSessionCommandReturnsResponseSynchronously(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid,
            @ForAll("evseStatuses") EvseStatus evseStatus) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE with given status
        Evse evse = createEvse(evseUid, evseStatus);
        evseRepo.save(evse);
        
        // Create command
        StartSessionCommand command = StartSessionCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .token(StartSessionCommand.Token.builder()
                        .uid(tokenUid)
                        .type("RFID")
                        .build())
                .locationId(locationId)
                .evseUid(evseUid)
                .connectorId("1")
                .build();
        
        // Execute and measure time
        long startTime = System.currentTimeMillis();
        CommandResponse response = service.startSession(command);
        long endTime = System.currentTimeMillis();
        
        // Verify: response is returned synchronously (within reasonable time)
        assert (endTime - startTime) < 1000 :
            "Command should respond within 1 second";
        
        // Verify: response has a valid result type
        assert response.getResult() != null :
            "Response must have a result type";
        
        // Verify: result is either ACCEPTED or a rejection type
        assert isValidResponseType(response.getResult()) :
            "Response must be ACCEPTED or a valid rejection type";
    }

    /**
     * Property: STOP_SESSION command always returns a response synchronously.
     * Validates: Requirements 6.6
     */
    @Property(tries = 100)
    void stopSessionCommandReturnsResponseSynchronously(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String sessionId,
            @ForAll("sessionStatuses") SessionStatus sessionStatus) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create session with given status if not testing "not found" case
        if (sessionStatus != null) {
            Session session = createSession(sessionId, sessionStatus);
            sessionRepo.save(session);
            
            // Create EVSE for the session
            Evse evse = createEvse(session.getEvseUid(), EvseStatus.CHARGING);
            evseRepo.save(evse);
        }
        
        // Create command
        StopSessionCommand command = StopSessionCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .sessionId(sessionId)
                .build();
        
        // Execute and measure time
        long startTime = System.currentTimeMillis();
        CommandResponse response = service.stopSession(command);
        long endTime = System.currentTimeMillis();
        
        // Verify: response is returned synchronously
        assert (endTime - startTime) < 1000 :
            "Command should respond within 1 second";
        
        // Verify: response has a valid result type
        assert response.getResult() != null :
            "Response must have a result type";
        
        // Verify: result is either ACCEPTED or REJECTED
        assert isValidResponseType(response.getResult()) :
            "Response must be ACCEPTED or a valid rejection type";
    }

    /**
     * Property: RESERVE_NOW command always returns a response synchronously.
     * Validates: Requirements 6.6
     */
    @Property(tries = 100)
    void reserveNowCommandReturnsResponseSynchronously(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid,
            @ForAll("evseStatuses") EvseStatus evseStatus) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE with given status
        Evse evse = createEvse(evseUid, evseStatus);
        evseRepo.save(evse);
        
        // Create command with future expiry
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
        
        // Execute and measure time
        long startTime = System.currentTimeMillis();
        CommandResponse response = service.reserveNow(command);
        long endTime = System.currentTimeMillis();
        
        // Verify: response is returned synchronously
        assert (endTime - startTime) < 1000 :
            "Command should respond within 1 second";
        
        // Verify: response has a valid result type
        assert response.getResult() != null :
            "Response must have a result type";
        
        // Verify: result is either ACCEPTED or a rejection type
        assert isValidResponseType(response.getResult()) :
            "Response must be ACCEPTED or a valid rejection type";
    }

    /**
     * Property: CANCEL_RESERVATION command always returns a response synchronously.
     * Validates: Requirements 6.6
     */
    @Property(tries = 100)
    void cancelReservationCommandReturnsResponseSynchronously(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String reservationId,
            @ForAll boolean reservationExists) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create reservation if it should exist
        if (reservationExists) {
            String evseUid = "EVSE-" + reservationId;
            Evse evse = createEvse(evseUid, EvseStatus.RESERVED);
            evseRepo.save(evse);
            
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .evse(evse)
                    .tokenUid("TOKEN-001")
                    .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                    .createdAt(Instant.now())
                    .build();
            reservationRepo.save(reservation);
        }
        
        // Create command
        CancelReservationCommand command = CancelReservationCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .reservationId(reservationId)
                .build();
        
        // Execute and measure time
        long startTime = System.currentTimeMillis();
        CommandResponse response = service.cancelReservation(command);
        long endTime = System.currentTimeMillis();
        
        // Verify: response is returned synchronously
        assert (endTime - startTime) < 1000 :
            "Command should respond within 1 second";
        
        // Verify: response has a valid result type
        assert response.getResult() != null :
            "Response must have a result type";
        
        // Verify: result is CANCELED_RESERVATION or UNKNOWN_RESERVATION
        assert response.getResult() == CommandResponse.CommandResponseType.CANCELED_RESERVATION ||
               response.getResult() == CommandResponse.CommandResponseType.UNKNOWN_RESERVATION :
            "Response must be CANCELED_RESERVATION or UNKNOWN_RESERVATION";
    }

    /**
     * Property: UNLOCK_CONNECTOR command always returns a response synchronously.
     * Validates: Requirements 6.6
     */
    @Property(tries = 100)
    void unlockConnectorCommandReturnsResponseSynchronously(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid,
            @ForAll @AlphaChars @StringLength(min = 1, max = 10) String connectorId,
            @ForAll("evseStatuses") EvseStatus evseStatus) {
        
        // Setup
        InMemoryEvseRepository evseRepo = new InMemoryEvseRepository();
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        PushService pushService = new NoOpPushService();
        CommandsService service = new CommandsService(evseRepo, sessionRepo, reservationRepo, pushService);
        
        // Create EVSE with connector
        Evse evse = createEvseWithConnector(evseUid, evseStatus, connectorId);
        evseRepo.save(evse);
        
        // Create command
        UnlockConnectorCommand command = UnlockConnectorCommand.builder()
                .responseUrl("http://emsp.example.com/callback")
                .locationId(locationId)
                .evseUid(evseUid)
                .connectorId(connectorId)
                .build();
        
        // Execute and measure time
        long startTime = System.currentTimeMillis();
        CommandResponse response = service.unlockConnector(command);
        long endTime = System.currentTimeMillis();
        
        // Verify: response is returned synchronously
        assert (endTime - startTime) < 1000 :
            "Command should respond within 1 second";
        
        // Verify: response has a valid result type
        assert response.getResult() != null :
            "Response must have a result type";
        
        // Verify: result is either ACCEPTED or a rejection type
        assert isValidResponseType(response.getResult()) :
            "Response must be ACCEPTED or a valid rejection type";
    }

    // ========== Providers ==========

    @Provide
    Arbitrary<EvseStatus> evseStatuses() {
        return Arbitraries.of(EvseStatus.values());
    }

    @Provide
    Arbitrary<SessionStatus> sessionStatuses() {
        return Arbitraries.of(SessionStatus.values());
    }

    // ========== Helper methods ==========

    private boolean isValidResponseType(CommandResponse.CommandResponseType type) {
        return type == CommandResponse.CommandResponseType.ACCEPTED ||
               type == CommandResponse.CommandResponseType.REJECTED ||
               type == CommandResponse.CommandResponseType.EVSE_OCCUPIED ||
               type == CommandResponse.CommandResponseType.EVSE_INOPERATIVE ||
               type == CommandResponse.CommandResponseType.FAILED ||
               type == CommandResponse.CommandResponseType.NOT_SUPPORTED ||
               type == CommandResponse.CommandResponseType.TIMEOUT ||
               type == CommandResponse.CommandResponseType.CANCELED_RESERVATION ||
               type == CommandResponse.CommandResponseType.UNKNOWN_RESERVATION;
    }

    private Evse createEvse(String evseUid, EvseStatus status) {
        return Evse.builder()
                .uid(evseUid)
                .evseId("EVSE-" + evseUid)
                .status(status)
                .lastUpdated(Instant.now())
                .connectors(new ArrayList<>())
                .build();
    }

    private Evse createEvseWithConnector(String evseUid, EvseStatus status, String connectorId) {
        Evse evse = createEvse(evseUid, status);
        Connector connector = Connector.builder()
                .id(connectorId)
                .evse(evse)
                .standard(ConnectorStandard.IEC_62196_T2)
                .format(ConnectorFormat.CABLE)
                .powerType(PowerType.AC_3_PHASE)
                .maxVoltage(400)
                .maxAmperage(32)
                .lastUpdated(Instant.now())
                .build();
        evse.getConnectors().add(connector);
        return evse;
    }

    private Session createSession(String sessionId, SessionStatus status) {
        return Session.builder()
                .id(sessionId)
                .countryCode("NL")
                .partyId("CPO")
                .startDateTime(Instant.now().minus(1, ChronoUnit.HOURS))
                .endDateTime(status == SessionStatus.COMPLETED ? Instant.now() : null)
                .kwh(BigDecimal.valueOf(10.5))
                .tokenUid("TOKEN-001")
                .tokenType("RFID")
                .authMethod(AuthMethod.AUTH_REQUEST)
                .locationId("LOC-001")
                .evseUid("EVSE-001")
                .connectorId("1")
                .currency("EUR")
                .status(status)
                .lastUpdated(Instant.now())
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

package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.AuthMethod;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.entity.SessionStatus;
import com.ocpi.cpo.exception.OcpiClientException;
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
import java.util.*;
import java.util.function.Function;

/**
 * Property-based tests for Session Lifecycle Consistency.
 * 
 * **Feature: ocpi-cpo-simulator, Property 7: Session Lifecycle Consistency**
 * **Validates: Requirements 4.1, 4.3**
 * 
 * For any charging session, the status transitions SHALL follow valid paths:
 * PENDING -> ACTIVE -> COMPLETED, and end_date_time SHALL only be set when
 * status is COMPLETED.
 */
class SessionLifecycleProperties {

    /**
     * Property: New session starts in PENDING status with no end_date_time.
     * Validates: Requirements 4.1
     */
    @Property(tries = 100)
    void newSessionStartsInPendingStatusWithNoEndDateTime(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String locationId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String evseUid,
            @ForAll @AlphaChars @StringLength(min = 5, max = 10) String connectorId) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create session
        Session session = Session.builder()
                .countryCode(countryCode.toUpperCase())
                .partyId(partyId.toUpperCase())
                .tokenUid(tokenUid)
                .tokenType("RFID")
                .authMethod(AuthMethod.AUTH_REQUEST)
                .locationId(locationId)
                .evseUid(evseUid)
                .connectorId(connectorId)
                .currency("EUR")
                .build();
        
        Session created = service.createSession(session);
        
        // Verify: session starts in PENDING status
        assert created.getStatus() == SessionStatus.PENDING :
            "New session should start in PENDING status";
        
        // Verify: end_date_time is not set
        assert created.getEndDateTime() == null :
            "New session should not have end_date_time set";
        
        // Verify: start_date_time is set
        assert created.getStartDateTime() != null :
            "New session should have start_date_time set";
        
        // Verify: kwh starts at zero
        assert created.getKwh().compareTo(BigDecimal.ZERO) == 0 :
            "New session should start with zero kwh";
    }

    /**
     * Property: Session can transition from PENDING to ACTIVE.
     * Validates: Requirements 4.1
     */
    @Property(tries = 100)
    void sessionCanTransitionFromPendingToActive(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        
        // Start session
        Session started = service.startSession(created.getId());
        
        // Verify: status is now ACTIVE
        assert started.getStatus() == SessionStatus.ACTIVE :
            "Session should transition to ACTIVE status";
        
        // Verify: end_date_time is still not set
        assert started.getEndDateTime() == null :
            "Active session should not have end_date_time set";
    }

    /**
     * Property: Session can transition from ACTIVE to COMPLETED with end_date_time.
     * Validates: Requirements 4.3
     */
    @Property(tries = 100)
    void sessionCanTransitionFromActiveToCompletedWithEndDateTime(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        Session started = service.startSession(created.getId());
        
        // Complete session
        Session completed = service.completeSession(started.getId());
        
        // Verify: status is COMPLETED
        assert completed.getStatus() == SessionStatus.COMPLETED :
            "Session should transition to COMPLETED status";
        
        // Verify: end_date_time is set
        assert completed.getEndDateTime() != null :
            "Completed session should have end_date_time set";
        
        // Verify: end_date_time is after start_date_time
        assert completed.getEndDateTime().isAfter(completed.getStartDateTime()) ||
               completed.getEndDateTime().equals(completed.getStartDateTime()) :
            "end_date_time should be >= start_date_time";
    }

    /**
     * Property: Session can transition directly from PENDING to COMPLETED.
     * Validates: Requirements 4.3
     */
    @Property(tries = 100)
    void sessionCanTransitionFromPendingToCompleted(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create session (stays in PENDING)
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        
        // Complete session directly from PENDING
        Session completed = service.completeSession(created.getId());
        
        // Verify: status is COMPLETED
        assert completed.getStatus() == SessionStatus.COMPLETED :
            "Session should transition to COMPLETED status";
        
        // Verify: end_date_time is set
        assert completed.getEndDateTime() != null :
            "Completed session should have end_date_time set";
    }

    /**
     * Property: Cannot start a session that is already ACTIVE.
     * Validates: Requirements 4.1
     */
    @Property(tries = 100)
    void cannotStartSessionThatIsAlreadyActive(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        // Try to start again - should fail
        boolean exceptionThrown = false;
        try {
            service.startSession(created.getId());
        } catch (OcpiClientException e) {
            exceptionThrown = true;
        }
        
        assert exceptionThrown :
            "Starting an already ACTIVE session should throw exception";
    }

    /**
     * Property: Cannot complete a session that is already COMPLETED.
     * Validates: Requirements 4.3
     */
    @Property(tries = 100)
    void cannotCompleteSessionThatIsAlreadyCompleted(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create, start, and complete session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        service.completeSession(created.getId());
        
        // Try to complete again - should fail
        boolean exceptionThrown = false;
        try {
            service.completeSession(created.getId());
        } catch (OcpiClientException e) {
            exceptionThrown = true;
        }
        
        assert exceptionThrown :
            "Completing an already COMPLETED session should throw exception";
    }

    /**
     * Property: end_date_time is only set when status is COMPLETED.
     * Validates: Requirements 4.3
     */
    @Property(tries = 100)
    void endDateTimeOnlySetWhenStatusIsCompleted(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        
        // Verify PENDING: no end_date_time
        assert created.getStatus() == SessionStatus.PENDING :
            "Session should be PENDING";
        assert created.getEndDateTime() == null :
            "PENDING session should not have end_date_time";
        
        // Start session
        Session started = service.startSession(created.getId());
        
        // Verify ACTIVE: no end_date_time
        assert started.getStatus() == SessionStatus.ACTIVE :
            "Session should be ACTIVE";
        assert started.getEndDateTime() == null :
            "ACTIVE session should not have end_date_time";
        
        // Complete session
        Session completed = service.completeSession(started.getId());
        
        // Verify COMPLETED: has end_date_time
        assert completed.getStatus() == SessionStatus.COMPLETED :
            "Session should be COMPLETED";
        assert completed.getEndDateTime() != null :
            "COMPLETED session should have end_date_time";
    }

    // ========== Helper methods ==========

    private Session createTestSession(String countryCode, String partyId, String tokenUid) {
        return Session.builder()
                .countryCode(countryCode.toUpperCase())
                .partyId(partyId.toUpperCase())
                .tokenUid(tokenUid)
                .tokenType("RFID")
                .authMethod(AuthMethod.AUTH_REQUEST)
                .locationId("LOC-001")
                .evseUid("EVSE-001")
                .connectorId("CONN-001")
                .currency("EUR")
                .build();
    }

    // ========== In-memory repository implementation ==========

    static class InMemorySessionRepository implements SessionRepository {
        private final Map<String, Session> storage = new HashMap<>();

        @Override
        public Page<Session> findByLastUpdatedGreaterThanEqual(Instant dateFrom, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public long countByLastUpdatedGreaterThanEqual(Instant dateFrom) {
            return storage.values().stream()
                    .filter(s -> s.getLastUpdated() != null && !s.getLastUpdated().isBefore(dateFrom))
                    .count();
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

        @Override
        public boolean existsById(String id) {
            return storage.containsKey(id);
        }

        @Override
        public void deleteById(String id) {
            storage.remove(id);
        }

        @Override
        public void delete(Session entity) {
            storage.remove(entity.getId());
        }

        @Override public <S extends Session> List<S> saveAll(Iterable<S> entities) {
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Session> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Session> findAllById(Iterable<String> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteAllById(Iterable<? extends String> ids) {}
        @Override public void deleteAll(Iterable<? extends Session> entities) {}
        @Override public void deleteAll() { storage.clear(); }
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
}

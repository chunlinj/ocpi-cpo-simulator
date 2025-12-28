package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.AuthMethod;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.entity.SessionStatus;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.SessionRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.DoubleRange;
import net.jqwik.api.constraints.StringLength;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

/**
 * Property-based tests for Session Energy Monotonicity.
 * 
 * **Feature: ocpi-cpo-simulator, Property 6: Session Energy Monotonicity**
 * **Validates: Requirements 4.2**
 * 
 * For any active charging session, the kwh value SHALL increase monotonically
 * over time (each update has kwh >= previous kwh).
 */
class SessionEnergyMonotonicityProperties {

    /**
     * Property: Energy can increase during session updates.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void energyCanIncreaseDuringSessionUpdates(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @DoubleRange(min = 0.1, max = 100.0) double energyIncrement) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        BigDecimal initialKwh = BigDecimal.ZERO;
        BigDecimal newKwh = BigDecimal.valueOf(energyIncrement).setScale(4, RoundingMode.HALF_UP);
        
        // Update with increased energy
        Session updated = service.updateSession(created.getId(), newKwh, null);
        
        // Verify: energy increased
        assert updated.getKwh().compareTo(initialKwh) >= 0 :
            "Energy should be >= initial value";
        assert updated.getKwh().compareTo(newKwh) == 0 :
            "Energy should match the new value";
    }

    /**
     * Property: Energy cannot decrease during session updates.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void energyCannotDecreaseDuringSessionUpdates(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @DoubleRange(min = 10.0, max = 100.0) double initialEnergy,
            @ForAll @DoubleRange(min = 0.1, max = 9.9) double lowerEnergy) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        BigDecimal initialKwh = BigDecimal.valueOf(initialEnergy).setScale(4, RoundingMode.HALF_UP);
        BigDecimal lowerKwh = BigDecimal.valueOf(lowerEnergy).setScale(4, RoundingMode.HALF_UP);
        
        // First update with initial energy
        service.updateSession(created.getId(), initialKwh, null);
        
        // Try to update with lower energy - should fail
        boolean exceptionThrown = false;
        try {
            service.updateSession(created.getId(), lowerKwh, null);
        } catch (OcpiClientException e) {
            exceptionThrown = true;
        }
        
        assert exceptionThrown :
            "Decreasing energy should throw exception";
    }

    /**
     * Property: Energy can stay the same during session updates.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void energyCanStayTheSameDuringSessionUpdates(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @DoubleRange(min = 0.1, max = 100.0) double energy) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        BigDecimal kwh = BigDecimal.valueOf(energy).setScale(4, RoundingMode.HALF_UP);
        
        // First update
        service.updateSession(created.getId(), kwh, null);
        
        // Second update with same value - should succeed
        Session updated = service.updateSession(created.getId(), kwh, null);
        
        assert updated.getKwh().compareTo(kwh) == 0 :
            "Energy should remain the same";
    }

    /**
     * Property: Multiple sequential energy increases are allowed.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void multipleSequentialEnergyIncreasesAreAllowed(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("increasingEnergySequence") List<Double> energySequence) {
        
        // Skip if sequence is empty
        if (energySequence.isEmpty()) {
            return;
        }
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        BigDecimal previousKwh = BigDecimal.ZERO;
        
        // Apply each energy update in sequence
        for (Double energy : energySequence) {
            BigDecimal newKwh = BigDecimal.valueOf(energy).setScale(4, RoundingMode.HALF_UP);
            Session updated = service.updateSession(created.getId(), newKwh, null);
            
            // Verify monotonicity
            assert updated.getKwh().compareTo(previousKwh) >= 0 :
                String.format("Energy should be monotonically increasing: previous=%s, current=%s",
                        previousKwh, updated.getKwh());
            
            previousKwh = updated.getKwh();
        }
    }

    /**
     * Property: Session transitions to ACTIVE when energy becomes positive.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void sessionTransitionsToActiveWhenEnergyBecomesPositive(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @DoubleRange(min = 0.1, max = 100.0) double energy) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create session (stays in PENDING)
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        
        assert created.getStatus() == SessionStatus.PENDING :
            "New session should be PENDING";
        
        BigDecimal newKwh = BigDecimal.valueOf(energy).setScale(4, RoundingMode.HALF_UP);
        
        // Update with positive energy - should transition to ACTIVE
        Session updated = service.updateSession(created.getId(), newKwh, null);
        
        assert updated.getStatus() == SessionStatus.ACTIVE :
            "Session should transition to ACTIVE when energy becomes positive";
    }

    /**
     * Property: Energy is preserved after session completion.
     * Validates: Requirements 4.2
     */
    @Property(tries = 100)
    void energyIsPreservedAfterSessionCompletion(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @DoubleRange(min = 0.1, max = 100.0) double finalEnergy) {
        
        // Setup
        InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        PushService pushService = new NoOpPushService();
        SessionsService service = new SessionsService(sessionRepo, pushService);
        
        // Create and start session
        Session session = createTestSession(countryCode, partyId, tokenUid);
        Session created = service.createSession(session);
        service.startSession(created.getId());
        
        BigDecimal finalKwh = BigDecimal.valueOf(finalEnergy).setScale(4, RoundingMode.HALF_UP);
        
        // Update with final energy
        service.updateSession(created.getId(), finalKwh, null);
        
        // Complete session
        Session completed = service.completeSession(created.getId());
        
        // Verify energy is preserved
        assert completed.getKwh().compareTo(finalKwh) == 0 :
            "Energy should be preserved after completion";
    }

    // ========== Providers ==========

    @Provide
    Arbitrary<List<Double>> increasingEnergySequence() {
        return Arbitraries.integers().between(1, 10)
                .flatMap(size -> {
                    List<Double> sequence = new ArrayList<>();
                    double current = 0.0;
                    for (int i = 0; i < size; i++) {
                        current += Math.random() * 10 + 0.1; // Always increase
                        sequence.add(current);
                    }
                    return Arbitraries.just(sequence);
                });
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

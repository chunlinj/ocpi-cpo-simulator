package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.AuthMethod;
import com.ocpi.cpo.entity.Cdr;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.entity.SessionStatus;
import com.ocpi.cpo.repository.CdrRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.StringLength;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;

/**
 * Property-based tests for CDR Generation Completeness.
 * 
 * **Feature: ocpi-cpo-simulator, Property 8: CDR Generation Completeness**
 * **Validates: Requirements 5.1, 5.4**
 * 
 * For any completed session, the generated CDR SHALL contain:
 * - matching session_id
 * - total_energy equal to final session kwh
 * - total_time equal to (end_date_time - start_date_time)
 */
class CdrGenerationCompletenessProperties {

    /**
     * Property: CDR session_id matches the source session's id.
     * Validates: Requirements 5.1
     */
    @Property(tries = 100)
    void cdrSessionIdMatchesSourceSession(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("validKwh") BigDecimal kwh,
            @ForAll("validDurationMinutes") int durationMinutes) {
        
        // Setup
        InMemoryCdrRepository cdrRepo = new InMemoryCdrRepository();
        PushService pushService = new NoOpPushService();
        CdrsService service = new CdrsService(cdrRepo, pushService);
        
        // Create a completed session
        Session completedSession = createCompletedSession(
                countryCode, partyId, tokenUid, kwh, durationMinutes);
        
        // Generate CDR
        Cdr cdr = service.createCdr(completedSession);
        
        // Verify: CDR session_id matches source session id
        assert cdr.getSessionId() != null :
            "CDR should have session_id set";
        assert cdr.getSessionId().equals(completedSession.getId()) :
            String.format("CDR session_id (%s) should match source session id (%s)",
                    cdr.getSessionId(), completedSession.getId());
    }

    /**
     * Property: CDR total_energy equals the session's final kwh value.
     * Validates: Requirements 5.1, 5.4
     */
    @Property(tries = 100)
    void cdrTotalEnergyEqualsSessionKwh(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("validKwh") BigDecimal kwh,
            @ForAll("validDurationMinutes") int durationMinutes) {
        
        // Setup
        InMemoryCdrRepository cdrRepo = new InMemoryCdrRepository();
        PushService pushService = new NoOpPushService();
        CdrsService service = new CdrsService(cdrRepo, pushService);
        
        // Create a completed session
        Session completedSession = createCompletedSession(
                countryCode, partyId, tokenUid, kwh, durationMinutes);
        
        // Generate CDR
        Cdr cdr = service.createCdr(completedSession);
        
        // Verify: CDR total_energy equals session kwh
        assert cdr.getTotalEnergy() != null :
            "CDR should have total_energy set";
        assert cdr.getTotalEnergy().compareTo(completedSession.getKwh()) == 0 :
            String.format("CDR total_energy (%s) should equal session kwh (%s)",
                    cdr.getTotalEnergy(), completedSession.getKwh());
    }

    /**
     * Property: CDR total_time equals (end_date_time - start_date_time) in hours.
     * Validates: Requirements 5.4
     */
    @Property(tries = 100)
    void cdrTotalTimeEqualsSessionDuration(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("validKwh") BigDecimal kwh,
            @ForAll("validDurationMinutes") int durationMinutes) {
        
        // Setup
        InMemoryCdrRepository cdrRepo = new InMemoryCdrRepository();
        PushService pushService = new NoOpPushService();
        CdrsService service = new CdrsService(cdrRepo, pushService);
        
        // Create a completed session
        Session completedSession = createCompletedSession(
                countryCode, partyId, tokenUid, kwh, durationMinutes);
        
        // Generate CDR
        Cdr cdr = service.createCdr(completedSession);
        
        // Calculate expected total_time in hours
        Duration duration = Duration.between(
                completedSession.getStartDateTime(), 
                completedSession.getEndDateTime());
        BigDecimal expectedTotalTimeHours = BigDecimal.valueOf(duration.toSeconds())
                .divide(BigDecimal.valueOf(3600), 4, RoundingMode.HALF_UP);
        
        // Verify: CDR total_time equals calculated duration
        assert cdr.getTotalTime() != null :
            "CDR should have total_time set";
        assert cdr.getTotalTime().compareTo(expectedTotalTimeHours) == 0 :
            String.format("CDR total_time (%s hours) should equal session duration (%s hours)",
                    cdr.getTotalTime(), expectedTotalTimeHours);
    }

    /**
     * Property: CDR contains all required fields from the session.
     * Validates: Requirements 5.1
     */
    @Property(tries = 100)
    void cdrContainsAllRequiredFieldsFromSession(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("validKwh") BigDecimal kwh,
            @ForAll("validDurationMinutes") int durationMinutes) {
        
        // Setup
        InMemoryCdrRepository cdrRepo = new InMemoryCdrRepository();
        PushService pushService = new NoOpPushService();
        CdrsService service = new CdrsService(cdrRepo, pushService);
        
        // Create a completed session
        Session completedSession = createCompletedSession(
                countryCode, partyId, tokenUid, kwh, durationMinutes);
        
        // Generate CDR
        Cdr cdr = service.createCdr(completedSession);
        
        // Verify: CDR contains all required fields from session
        assert cdr.getId() != null && !cdr.getId().isEmpty() :
            "CDR should have id set";
        assert cdr.getCountryCode().equals(completedSession.getCountryCode()) :
            "CDR country_code should match session";
        assert cdr.getPartyId().equals(completedSession.getPartyId()) :
            "CDR party_id should match session";
        assert cdr.getStartDateTime().equals(completedSession.getStartDateTime()) :
            "CDR start_date_time should match session";
        assert cdr.getEndDateTime().equals(completedSession.getEndDateTime()) :
            "CDR end_date_time should match session";
        assert cdr.getTokenUid().equals(completedSession.getTokenUid()) :
            "CDR token_uid should match session";
        assert cdr.getTokenType().equals(completedSession.getTokenType()) :
            "CDR token_type should match session";
        assert cdr.getAuthMethod().equals(completedSession.getAuthMethod()) :
            "CDR auth_method should match session";
        assert cdr.getLocationId().equals(completedSession.getLocationId()) :
            "CDR location_id should match session";
        assert cdr.getEvseUid().equals(completedSession.getEvseUid()) :
            "CDR evse_uid should match session";
        assert cdr.getConnectorId().equals(completedSession.getConnectorId()) :
            "CDR connector_id should match session";
        assert cdr.getCurrency().equals(completedSession.getCurrency()) :
            "CDR currency should match session";
        assert cdr.getTotalCost() != null :
            "CDR should have total_cost set";
        assert cdr.getLastUpdated() != null :
            "CDR should have last_updated set";
    }

    /**
     * Property: CDR authorization_reference matches session when present.
     * Validates: Requirements 5.1
     */
    @Property(tries = 100)
    void cdrAuthorizationReferenceMatchesSessionWhenPresent(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String authRef,
            @ForAll("validKwh") BigDecimal kwh,
            @ForAll("validDurationMinutes") int durationMinutes) {
        
        // Setup
        InMemoryCdrRepository cdrRepo = new InMemoryCdrRepository();
        PushService pushService = new NoOpPushService();
        CdrsService service = new CdrsService(cdrRepo, pushService);
        
        // Create a completed session with authorization_reference
        Session completedSession = createCompletedSessionWithAuthRef(
                countryCode, partyId, tokenUid, authRef, kwh, durationMinutes);
        
        // Generate CDR
        Cdr cdr = service.createCdr(completedSession);
        
        // Verify: CDR authorization_reference matches session
        assert cdr.getAuthorizationReference() != null :
            "CDR should have authorization_reference when session has it";
        assert cdr.getAuthorizationReference().equals(completedSession.getAuthorizationReference()) :
            String.format("CDR authorization_reference (%s) should match session (%s)",
                    cdr.getAuthorizationReference(), completedSession.getAuthorizationReference());
    }

    // ========== Arbitrary providers ==========

    @Provide
    Arbitrary<BigDecimal> validKwh() {
        // Energy between 0.0001 and 100.0000 kWh with 4 decimal places
        return Arbitraries.bigDecimals()
                .between(new BigDecimal("0.0001"), new BigDecimal("100.0000"))
                .ofScale(4);
    }

    @Provide
    Arbitrary<Integer> validDurationMinutes() {
        // Duration between 1 minute and 24 hours (1440 minutes)
        return Arbitraries.integers().between(1, 1440);
    }

    // ========== Helper methods ==========

    private Session createCompletedSession(String countryCode, String partyId, 
            String tokenUid, BigDecimal kwh, int durationMinutes) {
        
        String sessionId = UUID.randomUUID().toString();
        Instant startTime = Instant.now().minus(durationMinutes, ChronoUnit.MINUTES);
        Instant endTime = Instant.now();
        
        return Session.builder()
                .id(sessionId)
                .countryCode(countryCode.toUpperCase())
                .partyId(partyId.toUpperCase())
                .tokenUid(tokenUid)
                .tokenType("RFID")
                .authMethod(AuthMethod.AUTH_REQUEST)
                .locationId("LOC-001")
                .evseUid("EVSE-001")
                .connectorId("CONN-001")
                .currency("EUR")
                .kwh(kwh.setScale(4, RoundingMode.HALF_UP))
                .startDateTime(startTime)
                .endDateTime(endTime)
                .status(SessionStatus.COMPLETED)
                .lastUpdated(Instant.now())
                .build();
    }

    private Session createCompletedSessionWithAuthRef(String countryCode, String partyId,
            String tokenUid, String authRef, BigDecimal kwh, int durationMinutes) {
        
        Session session = createCompletedSession(countryCode, partyId, tokenUid, kwh, durationMinutes);
        session.setAuthorizationReference(authRef);
        return session;
    }

    // ========== In-memory repository implementation ==========

    static class InMemoryCdrRepository implements CdrRepository {
        private final Map<String, Cdr> storage = new HashMap<>();

        @Override
        public Page<Cdr> findByLastUpdatedGreaterThanEqual(Instant dateFrom, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public long countByLastUpdatedGreaterThanEqual(Instant dateFrom) {
            return storage.values().stream()
                    .filter(c -> c.getLastUpdated() != null && !c.getLastUpdated().isBefore(dateFrom))
                    .count();
        }

        @Override
        public Cdr findBySessionId(String sessionId) {
            return storage.values().stream()
                    .filter(c -> sessionId.equals(c.getSessionId()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public <S extends Cdr> S save(S entity) {
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<Cdr> findById(String id) {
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
        public void delete(Cdr entity) {
            storage.remove(entity.getId());
        }

        @Override public <S extends Cdr> List<S> saveAll(Iterable<S> entities) {
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Cdr> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Cdr> findAllById(Iterable<String> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteAllById(Iterable<? extends String> ids) {}
        @Override public void deleteAll(Iterable<? extends Cdr> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends Cdr> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends Cdr> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<Cdr> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<String> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Cdr getOne(String id) { return storage.get(id); }
        @Override public Cdr getById(String id) { return storage.get(id); }
        @Override public Cdr getReferenceById(String id) { return storage.get(id); }
        @Override public <S extends Cdr> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Cdr> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Cdr> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Cdr> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends Cdr> long count(Example<S> example) { return 0; }
        @Override public <S extends Cdr> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Cdr, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Cdr> findAll(Sort sort) { return List.of(); }
        @Override public Page<Cdr> findAll(Pageable pageable) { return Page.empty(); }
    }
}

package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.Credentials;
import com.ocpi.cpo.entity.CpoConfig;
import com.ocpi.cpo.entity.EmspStatus;
import com.ocpi.cpo.entity.OnlineToken;
import com.ocpi.cpo.entity.RegisteredEmsp;
import com.ocpi.cpo.repository.CpoConfigRepository;
import com.ocpi.cpo.repository.OnlineTokenRepository;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.StringLength;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;

/**
 * Property-based tests for CredentialsService.
 * 
 * **Feature: ocpi-cpo-simulator, Property 3: Credential Storage Consistency**
 * **Validates: Requirements 1.3, 1.4**
 * 
 * For any valid credentials submitted via PUT request, retrieving the credentials
 * SHALL return the same token and endpoint information that was stored.
 */
class CredentialsServiceProperties {

    private static final String BASE_URL = "http://localhost:8080";

    /**
     * Property: After registration, eMSP credentials are stored correctly.
     * Validates: Requirements 1.3
     */
    @Property(tries = 100)
    void registeredCredentialsAreStoredCorrectly(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 5, max = 50) String businessName,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String emspToken) {
        
        // Setup
        InMemoryEmspRepository emspRepo = new InMemoryEmspRepository();
        InMemoryOnlineTokenRepository onlineTokenRepo = new InMemoryOnlineTokenRepository();
        InMemoryCpoConfigRepository cpoConfigRepo = new InMemoryCpoConfigRepository();
        
        // Create CPO config
        CpoConfig cpoConfig = CpoConfig.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .build();
        cpoConfigRepo.save(cpoConfig);
        
        CredentialsService service = new CredentialsService(emspRepo, onlineTokenRepo, cpoConfigRepo);
        
        // Generate token_a for registration
        String tokenA = service.generateTokenA(countryCode.toUpperCase(), partyId.toUpperCase(), 
                "https://emsp.example.com/ocpi/versions");
        
        // Create eMSP credentials for registration
        Credentials emspCredentials = Credentials.builder()
                .token(emspToken)
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId(partyId.toUpperCase())
                        .countryCode(countryCode.toUpperCase())
                        .businessDetails(Credentials.BusinessDetails.builder()
                                .name(businessName)
                                .build())
                        .build()))
                .build();
        
        // Register credentials
        Credentials cpoCredentials = service.registerCredentials(tokenA, emspCredentials, BASE_URL);
        
        // Verify: token_c is returned
        assert cpoCredentials.getToken() != null : 
            "CPO should return a token_c";
        assert !cpoCredentials.getToken().isEmpty() : 
            "token_c should not be empty";
        
        // Verify: eMSP is stored with correct data
        Optional<RegisteredEmsp> storedEmsp = emspRepo.findByCountryCodeAndPartyId(
                countryCode.toUpperCase(), partyId.toUpperCase());
        
        assert storedEmsp.isPresent() : 
            "eMSP should be stored in repository";
        
        RegisteredEmsp emsp = storedEmsp.get();
        
        assert emsp.getStatus() == EmspStatus.REGISTERED : 
            "eMSP status should be REGISTERED";
        assert emsp.getEmspToken().equals(emspToken) : 
            "eMSP token should be stored correctly";
        assert emsp.getTokenC() != null : 
            "token_c should be stored";
        assert emsp.getTokenC().equals(cpoCredentials.getToken()) : 
            "Stored token_c should match returned token_c";
        assert emsp.getTokenA() == null : 
            "token_a should be invalidated after registration";
        assert emsp.getBusinessName().equals(businessName) : 
            "Business name should be stored correctly";
    }

    /**
     * Property: After update, credentials are updated correctly.
     * Validates: Requirements 1.3, 1.4
     */
    @Property(tries = 100)
    void updatedCredentialsAreStoredCorrectly(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String initialEmspToken,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String newEmspToken) {
        
        // Ensure tokens are different
        if (initialEmspToken.equals(newEmspToken)) {
            return; // Skip this case
        }
        
        // Setup
        InMemoryEmspRepository emspRepo = new InMemoryEmspRepository();
        InMemoryOnlineTokenRepository onlineTokenRepo = new InMemoryOnlineTokenRepository();
        InMemoryCpoConfigRepository cpoConfigRepo = new InMemoryCpoConfigRepository();
        
        // Create CPO config
        CpoConfig cpoConfig = CpoConfig.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .build();
        cpoConfigRepo.save(cpoConfig);
        
        CredentialsService service = new CredentialsService(emspRepo, onlineTokenRepo, cpoConfigRepo);
        
        // First, register the eMSP
        String tokenA = service.generateTokenA(countryCode.toUpperCase(), partyId.toUpperCase(), 
                "https://emsp.example.com/ocpi/versions");
        
        Credentials initialCredentials = Credentials.builder()
                .token(initialEmspToken)
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId(partyId.toUpperCase())
                        .countryCode(countryCode.toUpperCase())
                        .build()))
                .build();
        
        Credentials cpoCredentials = service.registerCredentials(tokenA, initialCredentials, BASE_URL);
        String initialTokenC = cpoCredentials.getToken();
        
        // Now update credentials
        Credentials updatedCredentials = Credentials.builder()
                .token(newEmspToken)
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId(partyId.toUpperCase())
                        .countryCode(countryCode.toUpperCase())
                        .build()))
                .build();
        
        Credentials newCpoCredentials = service.updateCredentials(initialTokenC, updatedCredentials, BASE_URL);
        
        // Verify: new token_c is returned
        assert newCpoCredentials.getToken() != null : 
            "CPO should return a new token_c";
        assert !newCpoCredentials.getToken().equals(initialTokenC) : 
            "New token_c should be different from initial token_c";
        
        // Verify: eMSP is updated with correct data
        Optional<RegisteredEmsp> storedEmsp = emspRepo.findByTokenC(newCpoCredentials.getToken());
        
        assert storedEmsp.isPresent() : 
            "eMSP should be findable by new token_c";
        
        RegisteredEmsp emsp = storedEmsp.get();
        
        assert emsp.getEmspToken().equals(newEmspToken) : 
            "eMSP token should be updated to new value";
        assert emsp.getTokenC().equals(newCpoCredentials.getToken()) : 
            "Stored token_c should match returned token_c";
        
        // Old token_c should no longer work
        Optional<RegisteredEmsp> oldTokenLookup = emspRepo.findByTokenC(initialTokenC);
        assert oldTokenLookup.isEmpty() : 
            "Old token_c should no longer be valid";
    }

    /**
     * Property: Token_a is invalidated after successful registration.
     * Validates: Requirements 1.3
     */
    @Property(tries = 100)
    void tokenAIsInvalidatedAfterRegistration(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String emspToken) {
        
        // Setup
        InMemoryEmspRepository emspRepo = new InMemoryEmspRepository();
        InMemoryOnlineTokenRepository onlineTokenRepo = new InMemoryOnlineTokenRepository();
        InMemoryCpoConfigRepository cpoConfigRepo = new InMemoryCpoConfigRepository();
        
        CpoConfig cpoConfig = CpoConfig.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .build();
        cpoConfigRepo.save(cpoConfig);
        
        CredentialsService service = new CredentialsService(emspRepo, onlineTokenRepo, cpoConfigRepo);
        
        // Generate token_a
        String tokenA = service.generateTokenA(countryCode.toUpperCase(), partyId.toUpperCase(), 
                "https://emsp.example.com/ocpi/versions");
        
        // Verify token_a exists before registration
        Optional<RegisteredEmsp> beforeReg = emspRepo.findByTokenA(tokenA);
        assert beforeReg.isPresent() : 
            "token_a should exist before registration";
        
        // Register
        Credentials emspCredentials = Credentials.builder()
                .token(emspToken)
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId(partyId.toUpperCase())
                        .countryCode(countryCode.toUpperCase())
                        .build()))
                .build();
        
        service.registerCredentials(tokenA, emspCredentials, BASE_URL);
        
        // Verify token_a is invalidated after registration
        Optional<RegisteredEmsp> afterReg = emspRepo.findByTokenA(tokenA);
        assert afterReg.isEmpty() : 
            "token_a should be invalidated after registration";
    }

    /**
     * Property: Delete removes eMSP from storage.
     * Validates: Requirements 1.4
     */
    @Property(tries = 100)
    void deleteRemovesEmspFromStorage(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String emspToken) {
        
        // Setup
        InMemoryEmspRepository emspRepo = new InMemoryEmspRepository();
        InMemoryOnlineTokenRepository onlineTokenRepo = new InMemoryOnlineTokenRepository();
        InMemoryCpoConfigRepository cpoConfigRepo = new InMemoryCpoConfigRepository();
        
        CpoConfig cpoConfig = CpoConfig.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .build();
        cpoConfigRepo.save(cpoConfig);
        
        CredentialsService service = new CredentialsService(emspRepo, onlineTokenRepo, cpoConfigRepo);
        
        // Register eMSP
        String tokenA = service.generateTokenA(countryCode.toUpperCase(), partyId.toUpperCase(), 
                "https://emsp.example.com/ocpi/versions");
        
        Credentials emspCredentials = Credentials.builder()
                .token(emspToken)
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId(partyId.toUpperCase())
                        .countryCode(countryCode.toUpperCase())
                        .build()))
                .build();
        
        Credentials cpoCredentials = service.registerCredentials(tokenA, emspCredentials, BASE_URL);
        String tokenC = cpoCredentials.getToken();
        
        // Verify eMSP exists
        assert emspRepo.findByTokenC(tokenC).isPresent() : 
            "eMSP should exist before deletion";
        
        // Delete
        service.deleteCredentials(tokenC);
        
        // Verify eMSP is removed
        assert emspRepo.findByTokenC(tokenC).isEmpty() : 
            "eMSP should be removed after deletion";
        assert emspRepo.findByCountryCodeAndPartyId(countryCode.toUpperCase(), partyId.toUpperCase()).isEmpty() : 
            "eMSP should not be findable by country/party after deletion";
    }

    // ========== In-memory repository implementations ==========

    static class InMemoryOnlineTokenRepository implements OnlineTokenRepository {
        private final Map<UUID, OnlineToken> storage = new HashMap<>();

        @Override
        public Optional<OnlineToken> findByToken(String token) {
            return storage.values().stream()
                    .filter(t -> token.equals(t.getToken()))
                    .findFirst();
        }

        @Override
        public boolean existsByTokenAndUsedFalse(String token) {
            return storage.values().stream()
                    .anyMatch(t -> token.equals(t.getToken()) && !t.getUsed());
        }

        @Override
        public <S extends OnlineToken> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override public <S extends OnlineToken> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public Optional<OnlineToken> findById(UUID uuid) { return Optional.ofNullable(storage.get(uuid)); }
        @Override public boolean existsById(UUID uuid) { return storage.containsKey(uuid); }
        @Override public List<OnlineToken> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<OnlineToken> findAllById(Iterable<UUID> uuids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(UUID uuid) { storage.remove(uuid); }
        @Override public void delete(OnlineToken entity) { storage.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends UUID> uuids) {}
        @Override public void deleteAll(Iterable<? extends OnlineToken> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends OnlineToken> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends OnlineToken> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<OnlineToken> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<UUID> uuids) {}
        @Override public void deleteAllInBatch() {}
        @Override public OnlineToken getOne(UUID uuid) { return storage.get(uuid); }
        @Override public OnlineToken getById(UUID uuid) { return storage.get(uuid); }
        @Override public OnlineToken getReferenceById(UUID uuid) { return storage.get(uuid); }
        @Override public <S extends OnlineToken> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends OnlineToken> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends OnlineToken> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends OnlineToken> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends OnlineToken> long count(Example<S> example) { return 0; }
        @Override public <S extends OnlineToken> boolean exists(Example<S> example) { return false; }
        @Override public <S extends OnlineToken, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<OnlineToken> findAll(Sort sort) { return List.of(); }
        @Override public Page<OnlineToken> findAll(Pageable pageable) { return Page.empty(); }
    }

    static class InMemoryEmspRepository implements RegisteredEmspRepository {
        private final Map<UUID, RegisteredEmsp> storage = new HashMap<>();

        @Override
        public Optional<RegisteredEmsp> findByTokenC(String tokenC) {
            return storage.values().stream()
                    .filter(e -> tokenC.equals(e.getTokenC()))
                    .findFirst();
        }

        @Override
        public Optional<RegisteredEmsp> findByTokenA(String tokenA) {
            return storage.values().stream()
                    .filter(e -> tokenA.equals(e.getTokenA()))
                    .findFirst();
        }

        @Override
        public Optional<RegisteredEmsp> findByCountryCodeAndPartyId(String countryCode, String partyId) {
            return storage.values().stream()
                    .filter(e -> countryCode.equals(e.getCountryCode()) && partyId.equals(e.getPartyId()))
                    .findFirst();
        }

        @Override
        public boolean existsByTokenC(String tokenC) {
            return findByTokenC(tokenC).isPresent();
        }

        @Override
        public boolean existsByTokenA(String tokenA) {
            return findByTokenA(tokenA).isPresent();
        }

        @Override
        public <S extends RegisteredEmsp> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(Instant.now());
            }
            if (entity.getUpdatedAt() == null) {
                entity.setUpdatedAt(Instant.now());
            }
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public void delete(RegisteredEmsp entity) {
            storage.remove(entity.getId());
        }

        @Override public <S extends RegisteredEmsp> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public Optional<RegisteredEmsp> findById(UUID uuid) { return Optional.ofNullable(storage.get(uuid)); }
        @Override public boolean existsById(UUID uuid) { return storage.containsKey(uuid); }
        @Override public List<RegisteredEmsp> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<RegisteredEmsp> findAllById(Iterable<UUID> uuids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(UUID uuid) { storage.remove(uuid); }
        @Override public void deleteAllById(Iterable<? extends UUID> uuids) {}
        @Override public void deleteAll(Iterable<? extends RegisteredEmsp> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends RegisteredEmsp> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends RegisteredEmsp> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<RegisteredEmsp> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<UUID> uuids) {}
        @Override public void deleteAllInBatch() {}
        @Override public RegisteredEmsp getOne(UUID uuid) { return storage.get(uuid); }
        @Override public RegisteredEmsp getById(UUID uuid) { return storage.get(uuid); }
        @Override public RegisteredEmsp getReferenceById(UUID uuid) { return storage.get(uuid); }
        @Override public <S extends RegisteredEmsp> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends RegisteredEmsp> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends RegisteredEmsp> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends RegisteredEmsp> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends RegisteredEmsp> long count(Example<S> example) { return 0; }
        @Override public <S extends RegisteredEmsp> boolean exists(Example<S> example) { return false; }
        @Override public <S extends RegisteredEmsp, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<RegisteredEmsp> findAll(Sort sort) { return List.of(); }
        @Override public Page<RegisteredEmsp> findAll(Pageable pageable) { return Page.empty(); }
    }

    static class InMemoryCpoConfigRepository implements CpoConfigRepository {
        private final Map<UUID, CpoConfig> storage = new HashMap<>();

        @Override
        public <S extends CpoConfig> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public List<CpoConfig> findAll() {
            return new ArrayList<>(storage.values());
        }

        @Override public <S extends CpoConfig> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public Optional<CpoConfig> findById(UUID uuid) { return Optional.ofNullable(storage.get(uuid)); }
        @Override public boolean existsById(UUID uuid) { return storage.containsKey(uuid); }
        @Override public List<CpoConfig> findAllById(Iterable<UUID> uuids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(UUID uuid) { storage.remove(uuid); }
        @Override public void delete(CpoConfig entity) { storage.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends UUID> uuids) {}
        @Override public void deleteAll(Iterable<? extends CpoConfig> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CpoConfig> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CpoConfig> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CpoConfig> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<UUID> uuids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CpoConfig getOne(UUID uuid) { return storage.get(uuid); }
        @Override public CpoConfig getById(UUID uuid) { return storage.get(uuid); }
        @Override public CpoConfig getReferenceById(UUID uuid) { return storage.get(uuid); }
        @Override public <S extends CpoConfig> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CpoConfig> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CpoConfig> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CpoConfig> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends CpoConfig> long count(Example<S> example) { return 0; }
        @Override public <S extends CpoConfig> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CpoConfig, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<CpoConfig> findAll(Sort sort) { return List.of(); }
        @Override public Page<CpoConfig> findAll(Pageable pageable) { return Page.empty(); }
    }
}

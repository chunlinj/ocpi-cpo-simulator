package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.TokenPatch;
import com.ocpi.cpo.entity.Token;
import com.ocpi.cpo.entity.TokenId;
import com.ocpi.cpo.entity.TokenType;
import com.ocpi.cpo.entity.WhitelistType;
import com.ocpi.cpo.repository.TokenRepository;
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
 * Property-based tests for Token Cache Consistency.
 * 
 * **Feature: ocpi-cpo-simulator, Property 12: Token Cache Consistency**
 * **Validates: Requirements 7.1, 7.2**
 * 
 * For any token submitted via PUT, a subsequent GET for the same
 * (country_code, party_id, uid) SHALL return the stored token data.
 */
class TokenCacheConsistencyProperties {

    /**
     * Property: Token stored via PUT can be retrieved via GET with same data.
     * Validates: Requirements 7.1
     */
    @Property(tries = 100)
    void tokenStoredViaPutCanBeRetrievedViaGet(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("tokenTypes") TokenType tokenType,
            @ForAll("whitelistTypes") WhitelistType whitelistType,
            @ForAll boolean valid) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create token to store
        Token tokenToStore = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(tokenType)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(valid)
                .whitelist(whitelistType)
                .lastUpdated(Instant.now())
                .build();
        
        // Store token via PUT
        Token storedToken = service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, tokenToStore);
        
        // Retrieve token via GET
        Optional<Token> retrievedOpt = service.getToken(normalizedCountryCode, normalizedPartyId, tokenUid);
        
        // Verify: token can be retrieved
        assert retrievedOpt.isPresent() : 
            "Token should be retrievable after PUT";
        
        Token retrieved = retrievedOpt.get();
        
        // Verify: all fields match
        assert retrieved.getCountryCode().equals(normalizedCountryCode) : 
            "Country code should match";
        assert retrieved.getPartyId().equals(normalizedPartyId) : 
            "Party ID should match";
        assert retrieved.getUid().equals(tokenUid) : 
            "Token UID should match";
        assert retrieved.getType() == tokenType : 
            "Token type should match";
        assert retrieved.getContractId().equals(tokenToStore.getContractId()) : 
            "Contract ID should match";
        assert retrieved.getIssuer().equals(tokenToStore.getIssuer()) : 
            "Issuer should match";
        assert retrieved.isValid() == valid : 
            "Valid flag should match";
        assert retrieved.getWhitelist() == whitelistType : 
            "Whitelist type should match";
    }

    /**
     * Property: Token updated via PUT overwrites previous data.
     * Validates: Requirements 7.1
     */
    @Property(tries = 100)
    void tokenUpdatedViaPutOverwritesPreviousData(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll boolean initialValid,
            @ForAll boolean updatedValid) {
        
        // Skip if values are the same (no actual update)
        if (initialValid == updatedValid) {
            return;
        }
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Store initial token
        Token initialToken = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-INITIAL")
                .issuer("Initial Issuer")
                .valid(initialValid)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, initialToken);
        
        // Update token with new data
        Token updatedToken = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.APP_USER)
                .contractId("CONTRACT-UPDATED")
                .issuer("Updated Issuer")
                .valid(updatedValid)
                .whitelist(WhitelistType.NEVER)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, updatedToken);
        
        // Retrieve and verify updated data
        Optional<Token> retrievedOpt = service.getToken(normalizedCountryCode, normalizedPartyId, tokenUid);
        
        assert retrievedOpt.isPresent() : 
            "Token should be retrievable after update";
        
        Token retrieved = retrievedOpt.get();
        
        assert retrieved.getType() == TokenType.APP_USER : 
            "Token type should be updated";
        assert retrieved.getContractId().equals("CONTRACT-UPDATED") : 
            "Contract ID should be updated";
        assert retrieved.getIssuer().equals("Updated Issuer") : 
            "Issuer should be updated";
        assert retrieved.isValid() == updatedValid : 
            "Valid flag should be updated";
        assert retrieved.getWhitelist() == WhitelistType.NEVER : 
            "Whitelist type should be updated";
    }

    /**
     * Property: Token patched via PATCH updates only specified fields.
     * Validates: Requirements 7.2
     */
    @Property(tries = 100)
    void tokenPatchedViaPatchUpdatesOnlySpecifiedFields(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Store initial token
        Token initialToken = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-ORIGINAL")
                .issuer("Original Issuer")
                .valid(true)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, initialToken);
        
        // Patch only the valid field
        TokenPatch patch = TokenPatch.builder()
                .valid(false)
                .build();
        
        service.patchToken(normalizedCountryCode, normalizedPartyId, tokenUid, patch);
        
        // Retrieve and verify
        Optional<Token> retrievedOpt = service.getToken(normalizedCountryCode, normalizedPartyId, tokenUid);
        
        assert retrievedOpt.isPresent() : 
            "Token should be retrievable after PATCH";
        
        Token retrieved = retrievedOpt.get();
        
        // Patched field should be updated
        assert !retrieved.isValid() : 
            "Valid flag should be updated by PATCH";
        
        // Non-patched fields should remain unchanged
        assert retrieved.getType() == TokenType.RFID : 
            "Token type should remain unchanged";
        assert retrieved.getContractId().equals("CONTRACT-ORIGINAL") : 
            "Contract ID should remain unchanged";
        assert retrieved.getIssuer().equals("Original Issuer") : 
            "Issuer should remain unchanged";
        assert retrieved.getWhitelist() == WhitelistType.ALWAYS : 
            "Whitelist type should remain unchanged";
    }

    /**
     * Property: Multiple tokens with different keys are stored independently.
     * Validates: Requirements 7.1
     */
    @Property(tries = 100)
    void multipleTokensWithDifferentKeysAreStoredIndependently(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode1,
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode2,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Ensure country codes are different
        String cc1 = countryCode1.toUpperCase();
        String cc2 = countryCode2.toUpperCase();
        if (cc1.equals(cc2)) {
            return; // Skip if same
        }
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedPartyId = partyId.toUpperCase();
        
        // Store two tokens with different country codes
        Token token1 = Token.builder()
                .countryCode(cc1)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-1")
                .issuer("Issuer 1")
                .valid(true)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        Token token2 = Token.builder()
                .countryCode(cc2)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.APP_USER)
                .contractId("CONTRACT-2")
                .issuer("Issuer 2")
                .valid(false)
                .whitelist(WhitelistType.NEVER)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(cc1, normalizedPartyId, tokenUid, token1);
        service.putToken(cc2, normalizedPartyId, tokenUid, token2);
        
        // Retrieve both tokens
        Optional<Token> retrieved1 = service.getToken(cc1, normalizedPartyId, tokenUid);
        Optional<Token> retrieved2 = service.getToken(cc2, normalizedPartyId, tokenUid);
        
        // Verify both exist and have correct data
        assert retrieved1.isPresent() : 
            "First token should be retrievable";
        assert retrieved2.isPresent() : 
            "Second token should be retrievable";
        
        assert retrieved1.get().getContractId().equals("CONTRACT-1") : 
            "First token should have its own contract ID";
        assert retrieved2.get().getContractId().equals("CONTRACT-2") : 
            "Second token should have its own contract ID";
        
        assert retrieved1.get().isValid() : 
            "First token should be valid";
        assert !retrieved2.get().isValid() : 
            "Second token should be invalid";
    }

    @Provide
    Arbitrary<TokenType> tokenTypes() {
        return Arbitraries.of(TokenType.values());
    }

    @Provide
    Arbitrary<WhitelistType> whitelistTypes() {
        return Arbitraries.of(WhitelistType.values());
    }

    // ========== In-memory repository implementation ==========

    static class InMemoryTokenRepository implements TokenRepository {
        private final Map<TokenId, Token> storage = new HashMap<>();

        @Override
        public Optional<Token> findByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid) {
            return Optional.ofNullable(storage.get(new TokenId(countryCode, partyId, uid)));
        }

        @Override
        public Optional<Token> findByUid(String uid) {
            return storage.values().stream()
                    .filter(t -> uid.equals(t.getUid()))
                    .findFirst();
        }

        @Override
        public boolean existsByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid) {
            return storage.containsKey(new TokenId(countryCode, partyId, uid));
        }

        @Override
        public void deleteByCountryCodeAndPartyIdAndUid(String countryCode, String partyId, String uid) {
            storage.remove(new TokenId(countryCode, partyId, uid));
        }

        @Override
        public <S extends Token> S save(S entity) {
            TokenId id = new TokenId(entity.getCountryCode(), entity.getPartyId(), entity.getUid());
            storage.put(id, entity);
            return entity;
        }

        @Override
        public Optional<Token> findById(TokenId tokenId) {
            return Optional.ofNullable(storage.get(tokenId));
        }

        @Override
        public boolean existsById(TokenId tokenId) {
            return storage.containsKey(tokenId);
        }

        @Override
        public void deleteById(TokenId tokenId) {
            storage.remove(tokenId);
        }

        @Override
        public void delete(Token entity) {
            TokenId id = new TokenId(entity.getCountryCode(), entity.getPartyId(), entity.getUid());
            storage.remove(id);
        }

        @Override public <S extends Token> List<S> saveAll(Iterable<S> entities) { 
            List<S> result = new ArrayList<>();
            entities.forEach(e -> result.add(save(e)));
            return result;
        }
        @Override public List<Token> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<Token> findAllById(Iterable<TokenId> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteAllById(Iterable<? extends TokenId> ids) {}
        @Override public void deleteAll(Iterable<? extends Token> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends Token> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends Token> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<Token> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<TokenId> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Token getOne(TokenId tokenId) { return storage.get(tokenId); }
        @Override public Token getById(TokenId tokenId) { return storage.get(tokenId); }
        @Override public Token getReferenceById(TokenId tokenId) { return storage.get(tokenId); }
        @Override public <S extends Token> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Token> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Token> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Token> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends Token> long count(Example<S> example) { return 0; }
        @Override public <S extends Token> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Token, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Token> findAll(Sort sort) { return List.of(); }
        @Override public Page<Token> findAll(Pageable pageable) { return Page.empty(); }
    }
}

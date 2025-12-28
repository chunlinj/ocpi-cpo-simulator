package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.AuthorizationInfo;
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
 * Property-based tests for Token Authorization Correctness.
 * 
 * **Feature: ocpi-cpo-simulator, Property 11: Token Authorization Correctness**
 * **Validates: Requirements 7.3, 7.4, 7.5**
 * 
 * For any token in the cache, authorization SHALL return ALLOWED if token.valid is true,
 * and SHALL return BLOCKED/EXPIRED/NOT_ALLOWED based on token state when token.valid is false.
 */
class TokenAuthorizationProperties {

    /**
     * Property: Valid tokens return ALLOWED status.
     * Validates: Requirements 7.4
     */
    @Property(tries = 100)
    void validTokensReturnAllowedStatus(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("tokenTypes") TokenType tokenType,
            @ForAll("whitelistTypes") WhitelistType whitelistType) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create and store a valid token
        Token validToken = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(tokenType)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(true)  // Token is valid
                .whitelist(whitelistType)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, validToken);
        
        // Authorize the token
        AuthorizationInfo authInfo = service.authorize(tokenUid, null);
        
        // Verify: valid token returns ALLOWED
        assert authInfo.getAllowed() == AuthorizationInfo.AllowedType.ALLOWED : 
            "Valid token should return ALLOWED status, got: " + authInfo.getAllowed();
        
        // Verify: token info is included
        assert authInfo.getToken() != null : 
            "Authorization response should include token info";
        assert authInfo.getToken().getUid().equals(tokenUid) : 
            "Token UID in response should match";
        
        // Verify: authorization reference is generated for allowed tokens
        assert authInfo.getAuthorizationReference() != null : 
            "Authorization reference should be generated for ALLOWED tokens";
    }

    /**
     * Property: Invalid tokens return rejection status (BLOCKED).
     * Validates: Requirements 7.5
     */
    @Property(tries = 100)
    void invalidTokensReturnBlockedStatus(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll("tokenTypes") TokenType tokenType,
            @ForAll("whitelistTypes") WhitelistType whitelistType) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create and store an invalid token
        Token invalidToken = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(tokenType)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(false)  // Token is invalid
                .whitelist(whitelistType)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, invalidToken);
        
        // Authorize the token
        AuthorizationInfo authInfo = service.authorize(tokenUid, null);
        
        // Verify: invalid token returns BLOCKED status
        assert authInfo.getAllowed() == AuthorizationInfo.AllowedType.BLOCKED : 
            "Invalid token should return BLOCKED status, got: " + authInfo.getAllowed();
        
        // Verify: token info is still included
        assert authInfo.getToken() != null : 
            "Authorization response should include token info even for blocked tokens";
        
        // Verify: no authorization reference for blocked tokens
        assert authInfo.getAuthorizationReference() == null : 
            "Authorization reference should NOT be generated for BLOCKED tokens";
    }

    /**
     * Property: Non-existent tokens return NOT_ALLOWED status.
     * Validates: Requirements 7.5
     */
    @Property(tries = 100)
    void nonExistentTokensReturnNotAllowedStatus(
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup with empty repository
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        // Authorize a non-existent token
        AuthorizationInfo authInfo = service.authorize(tokenUid, null);
        
        // Verify: non-existent token returns NOT_ALLOWED
        assert authInfo.getAllowed() == AuthorizationInfo.AllowedType.NOT_ALLOWED : 
            "Non-existent token should return NOT_ALLOWED status, got: " + authInfo.getAllowed();
        
        // Verify: no token info for non-existent tokens
        assert authInfo.getToken() == null : 
            "Authorization response should NOT include token info for non-existent tokens";
        
        // Verify: no authorization reference
        assert authInfo.getAuthorizationReference() == null : 
            "Authorization reference should NOT be generated for NOT_ALLOWED tokens";
    }

    /**
     * Property: Authorization status is consistent with token validity.
     * Validates: Requirements 7.3, 7.4, 7.5
     */
    @Property(tries = 100)
    void authorizationStatusIsConsistentWithTokenValidity(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll boolean isValid) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create and store token with specified validity
        Token token = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(isValid)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, token);
        
        // Authorize the token
        AuthorizationInfo authInfo = service.authorize(tokenUid, null);
        
        // Verify: authorization status matches token validity
        if (isValid) {
            assert authInfo.getAllowed() == AuthorizationInfo.AllowedType.ALLOWED : 
                "Valid token should return ALLOWED, got: " + authInfo.getAllowed();
        } else {
            assert authInfo.getAllowed() == AuthorizationInfo.AllowedType.BLOCKED : 
                "Invalid token should return BLOCKED, got: " + authInfo.getAllowed();
        }
    }

    /**
     * Property: Authorization includes info message.
     * Validates: Requirements 7.3
     */
    @Property(tries = 100)
    void authorizationIncludesInfoMessage(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid,
            @ForAll boolean isValid) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create and store token
        Token token = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(isValid)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, token);
        
        // Authorize the token
        AuthorizationInfo authInfo = service.authorize(tokenUid, null);
        
        // Verify: info message is included
        assert authInfo.getInfo() != null : 
            "Authorization response should include info message";
        assert authInfo.getInfo().getText() != null && !authInfo.getInfo().getText().isEmpty() : 
            "Info message text should not be empty";
        assert authInfo.getInfo().getLanguage() != null : 
            "Info message should have a language";
    }

    /**
     * Property: Token validity change affects authorization result.
     * Validates: Requirements 7.2, 7.4, 7.5
     */
    @Property(tries = 100)
    void tokenValidityChangeAffectsAuthorizationResult(
            @ForAll @AlphaChars @StringLength(min = 2, max = 2) String countryCode,
            @ForAll @AlphaChars @StringLength(min = 3, max = 3) String partyId,
            @ForAll @AlphaChars @StringLength(min = 10, max = 36) String tokenUid) {
        
        // Setup
        InMemoryTokenRepository tokenRepo = new InMemoryTokenRepository();
        TokensService service = new TokensService(tokenRepo);
        
        String normalizedCountryCode = countryCode.toUpperCase();
        String normalizedPartyId = partyId.toUpperCase();
        
        // Create and store a valid token
        Token token = Token.builder()
                .countryCode(normalizedCountryCode)
                .partyId(normalizedPartyId)
                .uid(tokenUid)
                .type(TokenType.RFID)
                .contractId("CONTRACT-" + tokenUid)
                .issuer("Test Issuer")
                .valid(true)
                .whitelist(WhitelistType.ALWAYS)
                .lastUpdated(Instant.now())
                .build();
        
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, token);
        
        // First authorization - should be ALLOWED
        AuthorizationInfo authInfo1 = service.authorize(tokenUid, null);
        assert authInfo1.getAllowed() == AuthorizationInfo.AllowedType.ALLOWED : 
            "Initially valid token should return ALLOWED";
        
        // Invalidate the token via PUT
        token.setValid(false);
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, token);
        
        // Second authorization - should be BLOCKED
        AuthorizationInfo authInfo2 = service.authorize(tokenUid, null);
        assert authInfo2.getAllowed() == AuthorizationInfo.AllowedType.BLOCKED : 
            "Invalidated token should return BLOCKED";
        
        // Re-validate the token
        token.setValid(true);
        service.putToken(normalizedCountryCode, normalizedPartyId, tokenUid, token);
        
        // Third authorization - should be ALLOWED again
        AuthorizationInfo authInfo3 = service.authorize(tokenUid, null);
        assert authInfo3.getAllowed() == AuthorizationInfo.AllowedType.ALLOWED : 
            "Re-validated token should return ALLOWED";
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

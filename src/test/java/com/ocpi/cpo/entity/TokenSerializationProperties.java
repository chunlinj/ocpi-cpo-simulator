package com.ocpi.cpo.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Property-based tests for Token serialization round-trip.
 * 
 * **Feature: ocpi-cpo-simulator, Property 1: OCPI Object Serialization Round-Trip (Token)**
 * **Validates: Requirements 3.5**
 * 
 * For any valid Token object, serializing to JSON and then parsing back
 * SHALL produce an equivalent object with all fields preserved.
 */
class TokenSerializationProperties {

    private final ObjectMapper objectMapper;

    TokenSerializationProperties() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * Property: Token serialization round-trip preserves all fields.
     * Validates: Requirements 3.5
     */
    @Property(tries = 100)
    void tokenSerializationRoundTripPreservesAllFields(
            @ForAll("validTokens") Token original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Token
        Token deserialized = objectMapper.readValue(json, Token.class);
        
        // Verify all fields are preserved
        assertEquals(original.getCountryCode(), deserialized.getCountryCode(), "Token countryCode should be preserved");
        assertEquals(original.getPartyId(), deserialized.getPartyId(), "Token partyId should be preserved");
        assertEquals(original.getUid(), deserialized.getUid(), "Token uid should be preserved");
        assertEquals(original.getType(), deserialized.getType(), "Token type should be preserved");
        assertEquals(original.getContractId(), deserialized.getContractId(), "Token contractId should be preserved");
        assertEquals(original.getIssuer(), deserialized.getIssuer(), "Token issuer should be preserved");
        assertEquals(original.isValid(), deserialized.isValid(), "Token valid should be preserved");
        assertEquals(original.getWhitelist(), deserialized.getWhitelist(), "Token whitelist should be preserved");
        assertEquals(original.getLastUpdated(), deserialized.getLastUpdated(), "Token lastUpdated should be preserved");
    }

    /**
     * Property: Valid token serialization round-trip.
     * Validates: Requirements 3.5
     */
    @Property(tries = 100)
    void validTokenSerializationRoundTrip(
            @ForAll("validActiveTokens") Token original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Token
        Token deserialized = objectMapper.readValue(json, Token.class);
        
        // Verify token is valid
        assertTrue(deserialized.isValid(), "Valid token should have valid=true");
    }

    /**
     * Property: Invalid token serialization round-trip.
     * Validates: Requirements 3.5
     */
    @Property(tries = 100)
    void invalidTokenSerializationRoundTrip(
            @ForAll("invalidTokens") Token original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Token
        Token deserialized = objectMapper.readValue(json, Token.class);
        
        // Verify token is invalid
        assertFalse(deserialized.isValid(), "Invalid token should have valid=false");
    }

    @Provide
    Arbitrary<Token> validTokens() {
        return Combinators.combine(
            Arbitraries.strings().alpha().ofLength(2).map(String::toUpperCase),  // countryCode
            Arbitraries.strings().alpha().ofLength(3).map(String::toUpperCase),  // partyId
            Arbitraries.strings().alpha().ofLength(36),  // uid
            Arbitraries.of(TokenType.values()),  // type
            Arbitraries.of(WhitelistType.values()),  // whitelist
            Arbitraries.of(true, false)  // valid
        ).as((countryCode, partyId, uid, type, whitelist, valid) -> 
            Token.builder()
                .countryCode(countryCode)
                .partyId(partyId)
                .uid(uid)
                .type(type)
                .contractId("CONTRACT-" + System.nanoTime())
                .issuer("Test Issuer")
                .valid(valid)
                .whitelist(whitelist)
                .lastUpdated(Instant.now())
                .build()
        );
    }

    @Provide
    Arbitrary<Token> validActiveTokens() {
        return Arbitraries.just(createValidToken());
    }

    @Provide
    Arbitrary<Token> invalidTokens() {
        return Arbitraries.just(createInvalidToken());
    }

    private Token createValidToken() {
        return Token.builder()
            .countryCode("NL")
            .partyId("MSP")
            .uid(java.util.UUID.randomUUID().toString())
            .type(TokenType.RFID)
            .contractId("CONTRACT-001")
            .issuer("Test eMSP")
            .valid(true)
            .whitelist(WhitelistType.ALWAYS)
            .lastUpdated(Instant.now())
            .build();
    }

    private Token createInvalidToken() {
        return Token.builder()
            .countryCode("NL")
            .partyId("MSP")
            .uid(java.util.UUID.randomUUID().toString())
            .type(TokenType.RFID)
            .contractId("CONTRACT-002")
            .issuer("Test eMSP")
            .valid(false)
            .whitelist(WhitelistType.NEVER)
            .lastUpdated(Instant.now())
            .build();
    }
}

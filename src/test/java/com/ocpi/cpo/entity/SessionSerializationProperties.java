package com.ocpi.cpo.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Property-based tests for Session serialization round-trip.
 * 
 * **Feature: ocpi-cpo-simulator, Property 1: OCPI Object Serialization Round-Trip (Session)**
 * **Validates: Requirements 4.5**
 * 
 * For any valid Session object, serializing to JSON and then parsing back
 * SHALL produce an equivalent object with all fields preserved.
 */
class SessionSerializationProperties {

    private final ObjectMapper objectMapper;

    SessionSerializationProperties() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * Property: Session serialization round-trip preserves all fields.
     * Validates: Requirements 4.5
     */
    @Property(tries = 100)
    void sessionSerializationRoundTripPreservesAllFields(
            @ForAll("validSessions") Session original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Session
        Session deserialized = objectMapper.readValue(json, Session.class);
        
        // Verify all fields are preserved
        assertEquals(original.getId(), deserialized.getId(), "Session id should be preserved");
        assertEquals(original.getCountryCode(), deserialized.getCountryCode(), "Session countryCode should be preserved");
        assertEquals(original.getPartyId(), deserialized.getPartyId(), "Session partyId should be preserved");
        assertEquals(original.getStartDateTime(), deserialized.getStartDateTime(), "Session startDateTime should be preserved");
        assertEquals(original.getEndDateTime(), deserialized.getEndDateTime(), "Session endDateTime should be preserved");
        assertEquals(0, original.getKwh().compareTo(deserialized.getKwh()), "Session kwh should be preserved");
        assertEquals(original.getTokenUid(), deserialized.getTokenUid(), "Session tokenUid should be preserved");
        assertEquals(original.getTokenType(), deserialized.getTokenType(), "Session tokenType should be preserved");
        assertEquals(original.getAuthMethod(), deserialized.getAuthMethod(), "Session authMethod should be preserved");
        assertEquals(original.getAuthorizationReference(), deserialized.getAuthorizationReference(), "Session authorizationReference should be preserved");
        assertEquals(original.getLocationId(), deserialized.getLocationId(), "Session locationId should be preserved");
        assertEquals(original.getEvseUid(), deserialized.getEvseUid(), "Session evseUid should be preserved");
        assertEquals(original.getConnectorId(), deserialized.getConnectorId(), "Session connectorId should be preserved");
        assertEquals(original.getMeterId(), deserialized.getMeterId(), "Session meterId should be preserved");
        assertEquals(original.getCurrency(), deserialized.getCurrency(), "Session currency should be preserved");
        if (original.getTotalCost() != null && deserialized.getTotalCost() != null) {
            assertEquals(0, original.getTotalCost().compareTo(deserialized.getTotalCost()), "Session totalCost should be preserved");
        } else {
            assertEquals(original.getTotalCost(), deserialized.getTotalCost(), "Session totalCost should be preserved");
        }
        assertEquals(original.getStatus(), deserialized.getStatus(), "Session status should be preserved");
        assertEquals(original.getLastUpdated(), deserialized.getLastUpdated(), "Session lastUpdated should be preserved");
    }

    /**
     * Property: Active session serialization round-trip.
     * Validates: Requirements 4.5
     */
    @Property(tries = 100)
    void activeSessionSerializationRoundTrip(
            @ForAll("activeSessions") Session original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Session
        Session deserialized = objectMapper.readValue(json, Session.class);
        
        // Verify status is ACTIVE
        assertEquals(SessionStatus.ACTIVE, deserialized.getStatus(), "Active session status should be preserved");
        assertNull(deserialized.getEndDateTime(), "Active session should not have endDateTime");
    }

    /**
     * Property: Completed session serialization round-trip.
     * Validates: Requirements 4.5
     */
    @Property(tries = 100)
    void completedSessionSerializationRoundTrip(
            @ForAll("completedSessions") Session original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Session
        Session deserialized = objectMapper.readValue(json, Session.class);
        
        // Verify status is COMPLETED
        assertEquals(SessionStatus.COMPLETED, deserialized.getStatus(), "Completed session status should be preserved");
        assertNotNull(deserialized.getEndDateTime(), "Completed session should have endDateTime");
    }

    @Provide
    Arbitrary<Session> validSessions() {
        return Combinators.combine(
            Arbitraries.strings().alpha().ofLength(36),  // id
            Arbitraries.strings().alpha().ofLength(2).map(String::toUpperCase),  // countryCode
            Arbitraries.strings().alpha().ofLength(3).map(String::toUpperCase),  // partyId
            Arbitraries.of(SessionStatus.values()),  // status
            Arbitraries.of(AuthMethod.values())  // authMethod
        ).as((id, countryCode, partyId, status, authMethod) -> {
            Instant now = Instant.now();
            return Session.builder()
                .id(id)
                .countryCode(countryCode)
                .partyId(partyId)
                .startDateTime(now.minusSeconds(3600))
                .endDateTime(status == SessionStatus.COMPLETED ? now : null)
                .kwh(new BigDecimal("15.5000"))
                .tokenUid(java.util.UUID.randomUUID().toString())
                .tokenType("RFID")
                .authMethod(authMethod)
                .authorizationReference("AUTH-" + System.nanoTime())
                .locationId(java.util.UUID.randomUUID().toString())
                .evseUid(java.util.UUID.randomUUID().toString())
                .connectorId("1")
                .meterId("METER-001")
                .currency("EUR")
                .totalCost(new BigDecimal("5.25"))
                .status(status)
                .lastUpdated(now)
                .build();
        });
    }

    @Provide
    Arbitrary<Session> activeSessions() {
        return Arbitraries.just(createActiveSession());
    }

    @Provide
    Arbitrary<Session> completedSessions() {
        return Arbitraries.just(createCompletedSession());
    }

    private Session createActiveSession() {
        Instant now = Instant.now();
        return Session.builder()
            .id(java.util.UUID.randomUUID().toString())
            .countryCode("NL")
            .partyId("CPO")
            .startDateTime(now.minusSeconds(1800))
            .endDateTime(null)
            .kwh(new BigDecimal("7.5000"))
            .tokenUid(java.util.UUID.randomUUID().toString())
            .tokenType("RFID")
            .authMethod(AuthMethod.WHITELIST)
            .locationId(java.util.UUID.randomUUID().toString())
            .evseUid(java.util.UUID.randomUUID().toString())
            .connectorId("1")
            .currency("EUR")
            .status(SessionStatus.ACTIVE)
            .lastUpdated(now)
            .build();
    }

    private Session createCompletedSession() {
        Instant now = Instant.now();
        return Session.builder()
            .id(java.util.UUID.randomUUID().toString())
            .countryCode("NL")
            .partyId("CPO")
            .startDateTime(now.minusSeconds(3600))
            .endDateTime(now)
            .kwh(new BigDecimal("22.5000"))
            .tokenUid(java.util.UUID.randomUUID().toString())
            .tokenType("RFID")
            .authMethod(AuthMethod.AUTH_REQUEST)
            .authorizationReference("AUTH-REF-001")
            .locationId(java.util.UUID.randomUUID().toString())
            .evseUid(java.util.UUID.randomUUID().toString())
            .connectorId("1")
            .meterId("METER-001")
            .currency("EUR")
            .totalCost(new BigDecimal("8.75"))
            .status(SessionStatus.COMPLETED)
            .lastUpdated(now)
            .build();
    }
}

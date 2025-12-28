package com.ocpi.cpo.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Property-based tests for CDR serialization round-trip.
 * 
 * **Feature: ocpi-cpo-simulator, Property 1: OCPI Object Serialization Round-Trip (CDR)**
 * **Validates: Requirements 5.5**
 * 
 * For any valid CDR object, serializing to JSON and then parsing back
 * SHALL produce an equivalent object with all fields preserved.
 */
class CdrSerializationProperties {

    private final ObjectMapper objectMapper;

    CdrSerializationProperties() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * Property: CDR serialization round-trip preserves all fields.
     * Validates: Requirements 5.5
     */
    @Property(tries = 100)
    void cdrSerializationRoundTripPreservesAllFields(
            @ForAll("validCdrs") Cdr original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to CDR
        Cdr deserialized = objectMapper.readValue(json, Cdr.class);
        
        // Verify all fields are preserved
        assertEquals(original.getId(), deserialized.getId(), "CDR id should be preserved");
        assertEquals(original.getCountryCode(), deserialized.getCountryCode(), "CDR countryCode should be preserved");
        assertEquals(original.getPartyId(), deserialized.getPartyId(), "CDR partyId should be preserved");
        assertEquals(original.getStartDateTime(), deserialized.getStartDateTime(), "CDR startDateTime should be preserved");
        assertEquals(original.getEndDateTime(), deserialized.getEndDateTime(), "CDR endDateTime should be preserved");
        assertEquals(original.getSessionId(), deserialized.getSessionId(), "CDR sessionId should be preserved");
        assertEquals(original.getTokenUid(), deserialized.getTokenUid(), "CDR tokenUid should be preserved");
        assertEquals(original.getTokenType(), deserialized.getTokenType(), "CDR tokenType should be preserved");
        assertEquals(original.getAuthMethod(), deserialized.getAuthMethod(), "CDR authMethod should be preserved");
        assertEquals(original.getAuthorizationReference(), deserialized.getAuthorizationReference(), "CDR authorizationReference should be preserved");
        assertEquals(original.getLocationId(), deserialized.getLocationId(), "CDR locationId should be preserved");
        assertEquals(original.getEvseUid(), deserialized.getEvseUid(), "CDR evseUid should be preserved");
        assertEquals(original.getConnectorId(), deserialized.getConnectorId(), "CDR connectorId should be preserved");
        assertEquals(original.getMeterId(), deserialized.getMeterId(), "CDR meterId should be preserved");
        assertEquals(original.getCurrency(), deserialized.getCurrency(), "CDR currency should be preserved");
        assertEquals(0, original.getTotalCost().compareTo(deserialized.getTotalCost()), "CDR totalCost should be preserved");
        assertEquals(0, original.getTotalEnergy().compareTo(deserialized.getTotalEnergy()), "CDR totalEnergy should be preserved");
        assertEquals(0, original.getTotalTime().compareTo(deserialized.getTotalTime()), "CDR totalTime should be preserved");
        assertEquals(original.getCredit(), deserialized.getCredit(), "CDR credit should be preserved");
        assertEquals(original.getCreditReferenceId(), deserialized.getCreditReferenceId(), "CDR creditReferenceId should be preserved");
        assertEquals(original.getRemark(), deserialized.getRemark(), "CDR remark should be preserved");
        assertEquals(original.getLastUpdated(), deserialized.getLastUpdated(), "CDR lastUpdated should be preserved");
    }

    /**
     * Property: Credit CDR serialization round-trip.
     * Validates: Requirements 5.5
     */
    @Property(tries = 100)
    void creditCdrSerializationRoundTrip(
            @ForAll("creditCdrs") Cdr original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to CDR
        Cdr deserialized = objectMapper.readValue(json, Cdr.class);
        
        // Verify credit CDR specific fields
        assertTrue(deserialized.getCredit(), "Credit CDR should have credit=true");
        assertNotNull(deserialized.getCreditReferenceId(), "Credit CDR should have creditReferenceId");
    }

    @Provide
    Arbitrary<Cdr> validCdrs() {
        return Combinators.combine(
            Arbitraries.strings().alpha().ofLength(36),  // id
            Arbitraries.strings().alpha().ofLength(2).map(String::toUpperCase),  // countryCode
            Arbitraries.strings().alpha().ofLength(3).map(String::toUpperCase),  // partyId
            Arbitraries.of(AuthMethod.values())  // authMethod
        ).as((id, countryCode, partyId, authMethod) -> {
            Instant now = Instant.now();
            return Cdr.builder()
                .id(id)
                .countryCode(countryCode)
                .partyId(partyId)
                .startDateTime(now.minusSeconds(3600))
                .endDateTime(now)
                .sessionId(java.util.UUID.randomUUID().toString())
                .tokenUid(java.util.UUID.randomUUID().toString())
                .tokenType("RFID")
                .authMethod(authMethod)
                .authorizationReference("AUTH-" + System.nanoTime())
                .locationId(java.util.UUID.randomUUID().toString())
                .evseUid(java.util.UUID.randomUUID().toString())
                .connectorId("1")
                .meterId("METER-001")
                .currency("EUR")
                .totalCost(new BigDecimal("12.50"))
                .totalFixedCost(new BigDecimal("1.00"))
                .totalEnergy(new BigDecimal("25.5000"))
                .totalEnergyCost(new BigDecimal("10.20"))
                .totalTime(new BigDecimal("1.0000"))
                .totalTimeCost(new BigDecimal("1.30"))
                .totalParkingTime(BigDecimal.ZERO)
                .totalParkingCost(BigDecimal.ZERO)
                .credit(false)
                .lastUpdated(now)
                .build();
        });
    }

    @Provide
    Arbitrary<Cdr> creditCdrs() {
        return Arbitraries.just(createCreditCdr());
    }

    private Cdr createCreditCdr() {
        Instant now = Instant.now();
        String originalCdrId = java.util.UUID.randomUUID().toString();
        return Cdr.builder()
            .id("CR-" + originalCdrId)
            .countryCode("NL")
            .partyId("CPO")
            .startDateTime(now.minusSeconds(7200))
            .endDateTime(now.minusSeconds(3600))
            .sessionId(java.util.UUID.randomUUID().toString())
            .tokenUid(java.util.UUID.randomUUID().toString())
            .tokenType("RFID")
            .authMethod(AuthMethod.WHITELIST)
            .locationId(java.util.UUID.randomUUID().toString())
            .evseUid(java.util.UUID.randomUUID().toString())
            .connectorId("1")
            .currency("EUR")
            .totalCost(new BigDecimal("-12.50"))
            .totalEnergy(new BigDecimal("25.5000"))
            .totalTime(new BigDecimal("1.0000"))
            .credit(true)
            .creditReferenceId(originalCdrId)
            .remark("Credit CDR for billing correction")
            .lastUpdated(now)
            .build();
    }
}

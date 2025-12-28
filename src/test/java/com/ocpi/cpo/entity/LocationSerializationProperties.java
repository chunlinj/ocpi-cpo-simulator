package com.ocpi.cpo.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Property-based tests for Location serialization round-trip.
 * 
 * **Feature: ocpi-cpo-simulator, Property 1: OCPI Object Serialization Round-Trip (Location)**
 * **Validates: Requirements 3.5, 3.6**
 * 
 * For any valid Location object, serializing to JSON and then parsing back
 * SHALL produce an equivalent object with all fields preserved.
 */
class LocationSerializationProperties {

    private final ObjectMapper objectMapper;

    LocationSerializationProperties() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * Property: Location serialization round-trip preserves all fields.
     * Validates: Requirements 3.5, 3.6
     */
    @Property(tries = 100)
    void locationSerializationRoundTripPreservesAllFields(
            @ForAll("validLocations") Location original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Location
        Location deserialized = objectMapper.readValue(json, Location.class);
        
        // Verify all fields are preserved
        assertEquals(original.getId(), deserialized.getId(), "Location id should be preserved");
        assertEquals(original.getCountryCode(), deserialized.getCountryCode(), "Location countryCode should be preserved");
        assertEquals(original.getPartyId(), deserialized.getPartyId(), "Location partyId should be preserved");
        assertEquals(original.isPublish(), deserialized.isPublish(), "Location publish should be preserved");
        assertEquals(original.getName(), deserialized.getName(), "Location name should be preserved");
        assertEquals(original.getAddress(), deserialized.getAddress(), "Location address should be preserved");
        assertEquals(original.getCity(), deserialized.getCity(), "Location city should be preserved");
        assertEquals(original.getPostalCode(), deserialized.getPostalCode(), "Location postalCode should be preserved");
        assertEquals(original.getCountry(), deserialized.getCountry(), "Location country should be preserved");
        assertEquals(0, original.getLatitude().compareTo(deserialized.getLatitude()), "Location latitude should be preserved");
        assertEquals(0, original.getLongitude().compareTo(deserialized.getLongitude()), "Location longitude should be preserved");
        assertEquals(original.getTimeZone(), deserialized.getTimeZone(), "Location timeZone should be preserved");
        assertEquals(original.getLastUpdated(), deserialized.getLastUpdated(), "Location lastUpdated should be preserved");
    }

    /**
     * Property: Location with EVSEs serialization round-trip preserves hierarchy.
     * Validates: Requirements 3.5, 3.6
     */
    @Property(tries = 100)
    void locationWithEvsesSerializationRoundTripPreservesHierarchy(
            @ForAll("validLocationsWithEvses") Location original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Location
        Location deserialized = objectMapper.readValue(json, Location.class);
        
        // Verify EVSEs count
        assertEquals(original.getEvses().size(), deserialized.getEvses().size(), "EVSE count should be preserved");
        
        // Verify each EVSE
        for (int i = 0; i < original.getEvses().size(); i++) {
            Evse originalEvse = original.getEvses().get(i);
            Evse deserializedEvse = deserialized.getEvses().get(i);
            
            assertEquals(originalEvse.getUid(), deserializedEvse.getUid(), "EVSE uid should be preserved");
            assertEquals(originalEvse.getEvseId(), deserializedEvse.getEvseId(), "EVSE evseId should be preserved");
            assertEquals(originalEvse.getStatus(), deserializedEvse.getStatus(), "EVSE status should be preserved");
            assertEquals(originalEvse.getLastUpdated(), deserializedEvse.getLastUpdated(), "EVSE lastUpdated should be preserved");
        }
    }

    /**
     * Property: Full location hierarchy serialization round-trip.
     * Validates: Requirements 3.5, 3.6
     */
    @Property(tries = 100)
    void fullLocationHierarchySerializationRoundTrip(
            @ForAll("validFullLocations") Location original) throws Exception {
        
        // Serialize to JSON
        String json = objectMapper.writeValueAsString(original);
        
        // Deserialize back to Location
        Location deserialized = objectMapper.readValue(json, Location.class);
        
        // Verify EVSEs
        assertEquals(original.getEvses().size(), deserialized.getEvses().size(), "EVSE count should be preserved");
        
        for (int i = 0; i < original.getEvses().size(); i++) {
            Evse originalEvse = original.getEvses().get(i);
            Evse deserializedEvse = deserialized.getEvses().get(i);
            
            // Verify connectors
            assertEquals(originalEvse.getConnectors().size(), deserializedEvse.getConnectors().size(), 
                "Connector count should be preserved");
            
            for (int j = 0; j < originalEvse.getConnectors().size(); j++) {
                Connector origConn = originalEvse.getConnectors().get(j);
                Connector deserConn = deserializedEvse.getConnectors().get(j);
                
                assertEquals(origConn.getId(), deserConn.getId(), "Connector id should be preserved");
                assertEquals(origConn.getStandard(), deserConn.getStandard(), "Connector standard should be preserved");
                assertEquals(origConn.getFormat(), deserConn.getFormat(), "Connector format should be preserved");
                assertEquals(origConn.getPowerType(), deserConn.getPowerType(), "Connector powerType should be preserved");
                assertEquals(origConn.getMaxVoltage(), deserConn.getMaxVoltage(), "Connector maxVoltage should be preserved");
                assertEquals(origConn.getMaxAmperage(), deserConn.getMaxAmperage(), "Connector maxAmperage should be preserved");
                assertEquals(origConn.getMaxElectricPower(), deserConn.getMaxElectricPower(), "Connector maxElectricPower should be preserved");
                assertEquals(origConn.getLastUpdated(), deserConn.getLastUpdated(), "Connector lastUpdated should be preserved");
            }
        }
    }

    @Provide
    Arbitrary<Location> validLocations() {
        return Combinators.combine(
            Arbitraries.strings().alpha().ofLength(36),  // id
            Arbitraries.strings().alpha().ofLength(2).map(String::toUpperCase),  // countryCode
            Arbitraries.strings().alpha().ofLength(3).map(String::toUpperCase),  // partyId
            Arbitraries.of(true, false),  // publish
            Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(50),  // name
            Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(100),  // address
            Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(50),  // city
            Arbitraries.of("Europe/Amsterdam", "America/New_York", "Asia/Tokyo", "UTC")  // timeZone
        ).as((id, countryCode, partyId, publish, name, address, city, tz) -> 
            Location.builder()
                .id(id)
                .countryCode(countryCode)
                .partyId(partyId)
                .publish(publish)
                .name(name)
                .address(address)
                .city(city)
                .postalCode("12345")
                .country("NLD")
                .latitude(new BigDecimal("52.370216"))
                .longitude(new BigDecimal("4.895168"))
                .timeZone(tz)
                .lastUpdated(Instant.now())
                .evses(new ArrayList<>())
                .build()
        );
    }

    @Provide
    Arbitrary<Location> validLocationsWithEvses() {
        return validLocations().flatMap(location -> 
            Arbitraries.integers().between(1, 3).flatMap(evseCount -> {
                List<Evse> evses = new ArrayList<>();
                for (int i = 0; i < evseCount; i++) {
                    evses.add(createEvse());
                }
                location.setEvses(evses);
                return Arbitraries.just(location);
            })
        );
    }

    @Provide
    Arbitrary<Location> validFullLocations() {
        return validLocations().flatMap(location ->
            Arbitraries.integers().between(1, 2).flatMap(evseCount -> {
                List<Evse> evses = new ArrayList<>();
                for (int i = 0; i < evseCount; i++) {
                    Evse evse = createEvse();
                    List<Connector> connectors = new ArrayList<>();
                    for (int j = 0; j < 2; j++) {
                        connectors.add(createConnector());
                    }
                    evse.setConnectors(connectors);
                    evses.add(evse);
                }
                location.setEvses(evses);
                return Arbitraries.just(location);
            })
        );
    }

    private Evse createEvse() {
        return Evse.builder()
            .uid(java.util.UUID.randomUUID().toString())
            .evseId("EVSE-" + System.nanoTime())
            .status(EvseStatus.AVAILABLE)
            .lastUpdated(Instant.now())
            .connectors(new ArrayList<>())
            .build();
    }

    private Connector createConnector() {
        return Connector.builder()
            .id(java.util.UUID.randomUUID().toString())
            .standard(ConnectorStandard.IEC_62196_T2)
            .format(ConnectorFormat.SOCKET)
            .powerType(PowerType.AC_3_PHASE)
            .maxVoltage(400)
            .maxAmperage(32)
            .maxElectricPower(22000)
            .lastUpdated(Instant.now())
            .build();
    }
}

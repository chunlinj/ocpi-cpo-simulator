package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Admin Controller for managing CPO data.
 * This is NOT part of OCPI spec, but needed for testing and simulation.
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_LENGTH = 32;
    private static final int DEFAULT_EXPIRY_DAYS = 30;

    private final OnlineTokenRepository onlineTokenRepository;
    private final LocationRepository locationRepository;
    private final EvseRepository evseRepository;
    private final ConnectorRepository connectorRepository;
    private final TariffRepository tariffRepository;

    /**
     * POST /admin/tokens - Generate a new online token (token_a).
     * 
     * @param request Optional request body with description and expiryDays
     * @return The generated token
     */
    @PostMapping("/tokens")
    public ResponseEntity<OcpiResponse<Map<String, Object>>> generateToken(
            @RequestBody(required = false) Map<String, Object> request) {
        
        String description = request != null ? (String) request.get("description") : null;
        Integer expiryDays = request != null && request.get("expiryDays") != null 
                ? ((Number) request.get("expiryDays")).intValue() 
                : DEFAULT_EXPIRY_DAYS;

        String tokenValue = generateSecureToken();
        
        OnlineToken token = OnlineToken.builder()
                .token(tokenValue)
                .description(description)
                .expiresAt(Instant.now().plus(expiryDays, ChronoUnit.DAYS))
                .build();
        
        onlineTokenRepository.save(token);
        
        log.info("Generated new online token: {} (expires in {} days)", 
                tokenValue.substring(0, 8) + "...", expiryDays);
        
        Map<String, Object> response = Map.of(
                "token", tokenValue,
                "description", description != null ? description : "",
                "expires_at", token.getExpiresAt().toString(),
                "usage", "Use this token in Authorization header: 'Token " + tokenValue + "' when calling POST /ocpi/2.2.1/credentials"
        );
        
        return ResponseEntity.ok(OcpiResponse.success(response));
    }

    /**
     * GET /admin/tokens - List all online tokens.
     */
    @GetMapping("/tokens")
    public ResponseEntity<OcpiResponse<List<Map<String, Object>>>> listTokens() {
        List<OnlineToken> tokens = onlineTokenRepository.findAll();
        
        List<Map<String, Object>> result = tokens.stream()
                .map(t -> Map.<String, Object>of(
                        "id", t.getId().toString(),
                        "token", maskToken(t.getToken()),
                        "description", t.getDescription() != null ? t.getDescription() : "",
                        "used", t.getUsed(),
                        "valid", t.isValid(),
                        "expires_at", t.getExpiresAt() != null ? t.getExpiresAt().toString() : "",
                        "created_at", t.getCreatedAt().toString()
                ))
                .toList();
        
        return ResponseEntity.ok(OcpiResponse.success(result));
    }

    /**
     * DELETE /admin/tokens/{id} - Delete an online token.
     */
    @DeleteMapping("/tokens/{id}")
    public ResponseEntity<OcpiResponse<Void>> deleteToken(@PathVariable String id) {
        onlineTokenRepository.deleteById(java.util.UUID.fromString(id));
        log.info("Deleted online token: {}", id);
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    /**
     * Generate a secure random token.
     */
    private String generateSecureToken() {
        byte[] bytes = new byte[TOKEN_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Mask a token for display (show first 8 chars only).
     */
    private String maskToken(String token) {
        if (token == null || token.length() <= 8) {
            return "****";
        }
        return token.substring(0, 8) + "..." + token.substring(token.length() - 4);
    }

    // ==================== Location Management ====================

    /**
     * POST /admin/locations - Create a new location.
     */
    @PostMapping("/locations")
    public ResponseEntity<OcpiResponse<Location>> createLocation(@RequestBody Map<String, Object> request) {
        String id = (String) request.getOrDefault("id", UUID.randomUUID().toString());
        
        Location location = Location.builder()
                .id(id)
                .countryCode((String) request.getOrDefault("country_code", "NL"))
                .partyId((String) request.getOrDefault("party_id", "CPO"))
                .publish(Boolean.TRUE.equals(request.get("publish")))
                .name((String) request.get("name"))
                .address((String) request.getOrDefault("address", "Unknown Address"))
                .city((String) request.getOrDefault("city", "Unknown City"))
                .postalCode((String) request.get("postal_code"))
                .country((String) request.getOrDefault("country", "NLD"))
                .latitude(new BigDecimal(request.getOrDefault("latitude", "52.3676").toString()))
                .longitude(new BigDecimal(request.getOrDefault("longitude", "4.9041").toString()))
                .timeZone((String) request.getOrDefault("time_zone", "Europe/Amsterdam"))
                .lastUpdated(Instant.now())
                .build();
        
        locationRepository.save(location);
        log.info("Created location: {}", id);
        
        return ResponseEntity.ok(OcpiResponse.success(location));
    }

    /**
     * GET /admin/locations - List all locations.
     */
    @GetMapping("/locations")
    public ResponseEntity<OcpiResponse<List<Location>>> listLocations() {
        List<Location> locations = locationRepository.findAll();
        return ResponseEntity.ok(OcpiResponse.success(locations));
    }

    /**
     * GET /admin/locations/{id} - Get a location by ID.
     */
    @GetMapping("/locations/{id}")
    public ResponseEntity<OcpiResponse<Location>> getLocation(@PathVariable String id) {
        return locationRepository.findById(id)
                .map(loc -> ResponseEntity.ok(OcpiResponse.success(loc)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * DELETE /admin/locations/{id} - Delete a location.
     */
    @DeleteMapping("/locations/{id}")
    public ResponseEntity<OcpiResponse<Void>> deleteLocation(@PathVariable String id) {
        locationRepository.deleteById(id);
        log.info("Deleted location: {}", id);
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    // ==================== EVSE Management ====================

    /**
     * POST /admin/locations/{locationId}/evses - Create a new EVSE.
     */
    @PostMapping("/locations/{locationId}/evses")
    public ResponseEntity<OcpiResponse<Evse>> createEvse(
            @PathVariable String locationId,
            @RequestBody Map<String, Object> request) {
        
        Location location = locationRepository.findById(locationId)
                .orElseThrow(() -> new RuntimeException("Location not found: " + locationId));
        
        String uid = (String) request.getOrDefault("uid", UUID.randomUUID().toString());
        String statusStr = (String) request.getOrDefault("status", "AVAILABLE");
        
        Evse evse = Evse.builder()
                .uid(uid)
                .location(location)
                .evseId((String) request.get("evse_id"))
                .status(EvseStatus.valueOf(statusStr.toUpperCase()))
                .lastUpdated(Instant.now())
                .build();
        
        evseRepository.save(evse);
        log.info("Created EVSE: {} in location: {}", uid, locationId);
        
        return ResponseEntity.ok(OcpiResponse.success(evse));
    }

    /**
     * GET /admin/locations/{locationId}/evses - List all EVSEs in a location.
     */
    @GetMapping("/locations/{locationId}/evses")
    public ResponseEntity<OcpiResponse<List<Evse>>> listEvses(@PathVariable String locationId) {
        Location location = locationRepository.findById(locationId)
                .orElseThrow(() -> new RuntimeException("Location not found: " + locationId));
        return ResponseEntity.ok(OcpiResponse.success(location.getEvses()));
    }

    /**
     * PUT /admin/evses/{uid}/status - Update EVSE status.
     */
    @PutMapping("/evses/{uid}/status")
    public ResponseEntity<OcpiResponse<Evse>> updateEvseStatus(
            @PathVariable String uid,
            @RequestBody Map<String, String> request) {
        
        Evse evse = evseRepository.findById(uid)
                .orElseThrow(() -> new RuntimeException("EVSE not found: " + uid));
        
        String statusStr = request.get("status");
        evse.setStatus(EvseStatus.valueOf(statusStr.toUpperCase()));
        evse.setLastUpdated(Instant.now());
        
        evseRepository.save(evse);
        log.info("Updated EVSE {} status to: {}", uid, statusStr);
        
        return ResponseEntity.ok(OcpiResponse.success(evse));
    }

    /**
     * DELETE /admin/evses/{uid} - Delete an EVSE.
     */
    @DeleteMapping("/evses/{uid}")
    public ResponseEntity<OcpiResponse<Void>> deleteEvse(@PathVariable String uid) {
        evseRepository.deleteById(uid);
        log.info("Deleted EVSE: {}", uid);
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    // ==================== Connector Management ====================

    /**
     * POST /admin/evses/{evseUid}/connectors - Create a new connector.
     */
    @SuppressWarnings("unchecked")
    @PostMapping("/evses/{evseUid}/connectors")
    public ResponseEntity<OcpiResponse<Connector>> createConnector(
            @PathVariable String evseUid,
            @RequestBody Map<String, Object> request) {
        
        Evse evse = evseRepository.findById(evseUid)
                .orElseThrow(() -> new RuntimeException("EVSE not found: " + evseUid));
        
        String id = (String) request.getOrDefault("id", "1");
        
        // Get tariff_ids if provided
        List<String> tariffIds = new ArrayList<>();
        if (request.get("tariff_ids") != null) {
            tariffIds = (List<String>) request.get("tariff_ids");
        }
        
        Connector connector = Connector.builder()
                .id(id)
                .evseUid(evseUid)
                .evse(evse)
                .standard(ConnectorStandard.valueOf(
                        ((String) request.getOrDefault("standard", "IEC_62196_T2")).toUpperCase()))
                .format(ConnectorFormat.valueOf(
                        ((String) request.getOrDefault("format", "SOCKET")).toUpperCase()))
                .powerType(PowerType.valueOf(
                        ((String) request.getOrDefault("power_type", "AC_3_PHASE")).toUpperCase()))
                .maxVoltage(((Number) request.getOrDefault("max_voltage", 400)).intValue())
                .maxAmperage(((Number) request.getOrDefault("max_amperage", 32)).intValue())
                .maxElectricPower(request.get("max_electric_power") != null 
                        ? ((Number) request.get("max_electric_power")).intValue() : null)
                .tariffIds(tariffIds)
                .lastUpdated(Instant.now())
                .build();
        
        connectorRepository.save(connector);
        log.info("Created connector: {} for EVSE: {} with tariffs: {}", id, evseUid, tariffIds);
        
        return ResponseEntity.ok(OcpiResponse.success(connector));
    }

    /**
     * GET /admin/evses/{evseUid}/connectors - List all connectors for an EVSE.
     */
    @GetMapping("/evses/{evseUid}/connectors")
    public ResponseEntity<OcpiResponse<List<Connector>>> listConnectors(@PathVariable String evseUid) {
        Evse evse = evseRepository.findById(evseUid)
                .orElseThrow(() -> new RuntimeException("EVSE not found: " + evseUid));
        return ResponseEntity.ok(OcpiResponse.success(evse.getConnectors()));
    }

    /**
     * DELETE /admin/connectors/{evseUid}/{connectorId} - Delete a connector.
     */
    @DeleteMapping("/connectors/{evseUid}/{connectorId}")
    public ResponseEntity<OcpiResponse<Void>> deleteConnector(
            @PathVariable String evseUid,
            @PathVariable String connectorId) {
        ConnectorId id = new ConnectorId(connectorId, evseUid);
        connectorRepository.deleteById(id);
        log.info("Deleted connector: {} from EVSE: {}", connectorId, evseUid);
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    // ==================== Tariff Management ====================

    /**
     * POST /admin/tariffs - Create a new tariff.
     */
    @PostMapping("/tariffs")
    public ResponseEntity<OcpiResponse<Tariff>> createTariff(@RequestBody Map<String, Object> request) {
        String id = (String) request.getOrDefault("id", UUID.randomUUID().toString());
        
        Tariff tariff = Tariff.builder()
                .id(id)
                .countryCode((String) request.getOrDefault("country_code", "NL"))
                .partyId((String) request.getOrDefault("party_id", "CPO"))
                .currency((String) request.getOrDefault("currency", "EUR"))
                .lastUpdated(Instant.now())
                .build();
        
        // Add price components if provided
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> elements = (List<Map<String, Object>>) request.get("elements");
        if (elements != null) {
            for (Map<String, Object> elementData : elements) {
                TariffElement element = TariffElement.builder().build();
                tariff.addElement(element);
                
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> priceComponents = 
                        (List<Map<String, Object>>) elementData.get("price_components");
                if (priceComponents != null) {
                    for (Map<String, Object> pcData : priceComponents) {
                        PriceComponent pc = PriceComponent.builder()
                                .type(TariffDimensionType.valueOf(
                                        ((String) pcData.getOrDefault("type", "ENERGY")).toUpperCase()))
                                .price(new BigDecimal(pcData.getOrDefault("price", "0.25").toString()))
                                .stepSize(((Number) pcData.getOrDefault("step_size", 1)).intValue())
                                .build();
                        element.addPriceComponent(pc);
                    }
                }
            }
        } else {
            // Create default tariff element with energy price
            TariffElement element = TariffElement.builder().build();
            tariff.addElement(element);
            
            BigDecimal price = request.get("price") != null 
                    ? new BigDecimal(request.get("price").toString()) 
                    : new BigDecimal("0.25");
            
            PriceComponent pc = PriceComponent.builder()
                    .type(TariffDimensionType.ENERGY)
                    .price(price)
                    .stepSize(1)
                    .build();
            element.addPriceComponent(pc);
        }
        
        tariffRepository.save(tariff);
        log.info("Created tariff: {}", id);
        
        return ResponseEntity.ok(OcpiResponse.success(tariff));
    }

    /**
     * GET /admin/tariffs - List all tariffs.
     */
    @GetMapping("/tariffs")
    public ResponseEntity<OcpiResponse<List<Tariff>>> listTariffs() {
        List<Tariff> tariffs = tariffRepository.findAll();
        return ResponseEntity.ok(OcpiResponse.success(tariffs));
    }

    /**
     * GET /admin/tariffs/{id} - Get a tariff by ID.
     */
    @GetMapping("/tariffs/{id}")
    public ResponseEntity<OcpiResponse<Tariff>> getTariff(@PathVariable String id) {
        return tariffRepository.findById(id)
                .map(t -> ResponseEntity.ok(OcpiResponse.success(t)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * DELETE /admin/tariffs/{id} - Delete a tariff.
     */
    @DeleteMapping("/tariffs/{id}")
    public ResponseEntity<OcpiResponse<Void>> deleteTariff(@PathVariable String id) {
        tariffRepository.deleteById(id);
        log.info("Deleted tariff: {}", id);
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    // ==================== Quick Setup ====================

    /**
     * POST /admin/setup/demo - Create demo data (location with EVSE, connector, and tariff).
     */
    @PostMapping("/setup/demo")
    public ResponseEntity<OcpiResponse<Map<String, Object>>> setupDemo() {
        // Create a tariff first (so connector can reference it)
        String tariffId = "TARIFF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Tariff tariff = Tariff.builder()
                .id(tariffId)
                .countryCode("NL")
                .partyId("CPO")
                .currency("EUR")
                .lastUpdated(Instant.now())
                .build();
        
        TariffElement element = TariffElement.builder().build();
        tariff.addElement(element);
        
        PriceComponent energyPrice = PriceComponent.builder()
                .type(TariffDimensionType.ENERGY)
                .price(new BigDecimal("0.25"))
                .stepSize(1)
                .build();
        element.addPriceComponent(energyPrice);
        
        tariffRepository.save(tariff);
        
        // Create a location
        String locationId = "LOC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Location location = Location.builder()
                .id(locationId)
                .countryCode("NL")
                .partyId("CPO")
                .publish(true)
                .name("Demo Charging Station")
                .address("Demo Street 123")
                .city("Amsterdam")
                .postalCode("1012AB")
                .country("NLD")
                .latitude(new BigDecimal("52.3676"))
                .longitude(new BigDecimal("4.9041"))
                .timeZone("Europe/Amsterdam")
                .lastUpdated(Instant.now())
                .build();
        locationRepository.save(location);
        
        // Create an EVSE
        String evseUid = "EVSE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Evse evse = Evse.builder()
                .uid(evseUid)
                .location(location)
                .evseId("NL*CPO*E" + evseUid.substring(5))
                .status(EvseStatus.AVAILABLE)
                .lastUpdated(Instant.now())
                .build();
        evseRepository.save(evse);
        
        // Create a connector with tariff reference
        Connector connector = Connector.builder()
                .id("1")
                .evseUid(evseUid)
                .evse(evse)
                .standard(ConnectorStandard.IEC_62196_T2)
                .format(ConnectorFormat.SOCKET)
                .powerType(PowerType.AC_3_PHASE)
                .maxVoltage(400)
                .maxAmperage(32)
                .maxElectricPower(22000)
                .tariffIds(List.of(tariffId))  // Link connector to tariff
                .lastUpdated(Instant.now())
                .build();
        connectorRepository.save(connector);
        
        log.info("Created demo data: location={}, evse={}, tariff={}", locationId, evseUid, tariffId);
        
        Map<String, Object> result = Map.of(
                "location_id", locationId,
                "evse_uid", evseUid,
                "connector_id", "1",
                "tariff_id", tariffId,
                "message", "Demo data created successfully"
        );
        
        return ResponseEntity.ok(OcpiResponse.success(result));
    }
}

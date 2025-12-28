package com.ocpi.cpo.integration;

import com.ocpi.cpo.dto.*;
import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.*;
import com.ocpi.cpo.service.CredentialsService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the reservation flow.
 * Tests RESERVE_NOW -> CANCEL_RESERVATION.
 * Requirements: 6.3, 6.4
 */
class ReservationIntegrationTest extends BaseIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private CredentialsService credentialsService;

    @Autowired
    private RegisteredEmspRepository emspRepository;

    @Autowired
    private CpoConfigRepository cpoConfigRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private EvseRepository evseRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    private String baseUrl;
    private String tokenC;
    private Location testLocation;
    private Evse testEvse;

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port;
        
        // Clean up existing data
        reservationRepository.deleteAll();
        evseRepository.deleteAll();
        locationRepository.deleteAll();
        emspRepository.deleteAll();
        cpoConfigRepository.deleteAll();
        
        // Create CPO config
        CpoConfig cpoConfig = CpoConfig.builder()
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .build();
        cpoConfigRepository.save(cpoConfig);
        
        // Register an eMSP and get token_c
        tokenC = registerEmsp();
        
        // Create test location with EVSE
        createTestLocationAndEvse();
    }

    @AfterEach
    void tearDown() {
        reservationRepository.deleteAll();
        evseRepository.deleteAll();
        locationRepository.deleteAll();
        emspRepository.deleteAll();
    }

    private String registerEmsp() {
        String tokenA = credentialsService.generateTokenA("DE", "RSV", 
                "https://reservation-emsp.example.com/ocpi/versions");
        
        Credentials emspCredentials = Credentials.builder()
                .token("reservation-emsp-token")
                .url("https://reservation-emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("RSV")
                        .countryCode("DE")
                        .build()))
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenA);
        
        HttpEntity<Credentials> request = new HttpEntity<>(emspCredentials, headers);
        
        ResponseEntity<OcpiResponse<Credentials>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        return response.getBody().getData().getToken();
    }

    private void createTestLocationAndEvse() {
        testLocation = Location.builder()
                .id("LOC-RSV-001")
                .countryCode("NL")
                .partyId("CPO")
                .publish(true)
                .name("Reservation Test Station")
                .address("Reservation Street 456")
                .city("Rotterdam")
                .postalCode("3000BB")
                .country("NLD")
                .latitude(new BigDecimal("51.9225"))
                .longitude(new BigDecimal("4.4792"))
                .timeZone("Europe/Amsterdam")
                .lastUpdated(Instant.now())
                .build();
        
        testEvse = Evse.builder()
                .uid("EVSE-RSV-001")
                .location(testLocation)
                .evseId("NL*CPO*E-RSV-001")
                .status(EvseStatus.AVAILABLE)
                .lastUpdated(Instant.now())
                .build();
        
        Connector connector = Connector.builder()
                .id("1")
                .evseUid(testEvse.getUid())
                .evse(testEvse)
                .standard(ConnectorStandard.IEC_62196_T2)
                .format(ConnectorFormat.CABLE)
                .powerType(PowerType.AC_3_PHASE)
                .maxVoltage(400)
                .maxAmperage(32)
                .maxElectricPower(22000)
                .lastUpdated(Instant.now())
                .build();
        
        testEvse.setConnectors(List.of(connector));
        testLocation.setEvses(List.of(testEvse));
        
        locationRepository.save(testLocation);
    }

    /**
     * Test complete reservation flow: RESERVE_NOW -> CANCEL_RESERVATION.
     * Requirements: 6.3, 6.4
     */
    @Test
    @DisplayName("Complete reservation flow: RESERVE_NOW -> CANCEL_RESERVATION")
    void testCompleteReservationFlow() {
        String reservationId = UUID.randomUUID().toString();
        Instant expiryDate = Instant.now().plus(1, ChronoUnit.HOURS);
        
        // Step 1: Create reservation
        ReserveNowCommand reserveCommand = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-001")
                        .type("RFID")
                        .contractId("DE-RSV-C001")
                        .build())
                .expiryDate(expiryDate)
                .reservationId(reservationId)
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> reserveRequest = new HttpEntity<>(reserveCommand, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> reserveResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                reserveRequest,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        // Verify reservation response
        assertThat(reserveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reserveResponse.getBody()).isNotNull();
        assertThat(reserveResponse.getBody().getStatusCode()).isEqualTo(1000);
        assertThat(reserveResponse.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.ACCEPTED);
        
        // Verify reservation was created
        assertThat(reservationRepository.findById(reservationId)).isPresent();
        
        // Verify EVSE status changed to RESERVED
        Evse reservedEvse = evseRepository.findById(testEvse.getUid()).orElseThrow();
        assertThat(reservedEvse.getStatus()).isEqualTo(EvseStatus.RESERVED);
        
        // Step 2: Cancel reservation
        CancelReservationCommand cancelCommand = CancelReservationCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .reservationId(reservationId)
                .build();
        
        HttpEntity<CancelReservationCommand> cancelRequest = new HttpEntity<>(cancelCommand, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> cancelResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/CANCEL_RESERVATION",
                HttpMethod.POST,
                cancelRequest,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        // Verify cancel response
        assertThat(cancelResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cancelResponse.getBody()).isNotNull();
        assertThat(cancelResponse.getBody().getStatusCode()).isEqualTo(1000);
        assertThat(cancelResponse.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.CANCELED_RESERVATION);
        
        // Verify reservation was deleted
        assertThat(reservationRepository.findById(reservationId)).isEmpty();
        
        // Verify EVSE status changed back to AVAILABLE
        Evse availableEvse = evseRepository.findById(testEvse.getUid()).orElseThrow();
        assertThat(availableEvse.getStatus()).isEqualTo(EvseStatus.AVAILABLE);
    }

    /**
     * Test RESERVE_NOW on occupied EVSE returns EVSE_OCCUPIED.
     * Requirements: 6.3
     */
    @Test
    @DisplayName("RESERVE_NOW on occupied EVSE returns EVSE_OCCUPIED")
    void testReserveOccupiedEvse() {
        // Set EVSE to CHARGING status
        testEvse.setStatus(EvseStatus.CHARGING);
        evseRepository.save(testEvse);
        
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-002")
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(UUID.randomUUID().toString())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.EVSE_OCCUPIED);
    }

    /**
     * Test RESERVE_NOW on already reserved EVSE returns EVSE_OCCUPIED.
     * Requirements: 6.3
     */
    @Test
    @DisplayName("RESERVE_NOW on already reserved EVSE returns EVSE_OCCUPIED")
    void testReserveAlreadyReservedEvse() {
        // Set EVSE to RESERVED status
        testEvse.setStatus(EvseStatus.RESERVED);
        evseRepository.save(testEvse);
        
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-003")
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(UUID.randomUUID().toString())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.EVSE_OCCUPIED);
    }

    /**
     * Test RESERVE_NOW on inoperative EVSE returns EVSE_INOPERATIVE.
     * Requirements: 6.3
     */
    @Test
    @DisplayName("RESERVE_NOW on inoperative EVSE returns EVSE_INOPERATIVE")
    void testReserveInoperativeEvse() {
        // Set EVSE to OUTOFORDER status
        testEvse.setStatus(EvseStatus.OUTOFORDER);
        evseRepository.save(testEvse);
        
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-004")
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(UUID.randomUUID().toString())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.EVSE_INOPERATIVE);
    }

    /**
     * Test CANCEL_RESERVATION for non-existent reservation returns UNKNOWN_RESERVATION.
     * Requirements: 6.4
     */
    @Test
    @DisplayName("CANCEL_RESERVATION for non-existent reservation returns UNKNOWN_RESERVATION")
    void testCancelNonExistentReservation() {
        CancelReservationCommand command = CancelReservationCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .reservationId("non-existent-reservation-id")
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<CancelReservationCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/CANCEL_RESERVATION",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.UNKNOWN_RESERVATION);
    }

    /**
     * Test RESERVE_NOW on non-existent EVSE returns REJECTED.
     * Requirements: 6.3
     */
    @Test
    @DisplayName("RESERVE_NOW on non-existent EVSE returns REJECTED")
    void testReserveNonExistentEvse() {
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-005")
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().plus(1, ChronoUnit.HOURS))
                .reservationId(UUID.randomUUID().toString())
                .locationId(testLocation.getId())
                .evseUid("non-existent-evse")
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.REJECTED);
    }

    /**
     * Test RESERVE_NOW with past expiry date returns REJECTED.
     * Requirements: 6.3
     */
    @Test
    @DisplayName("RESERVE_NOW with past expiry date returns REJECTED")
    void testReserveWithPastExpiryDate() {
        ReserveNowCommand command = ReserveNowCommand.builder()
                .responseUrl("https://reservation-emsp.example.com/callback")
                .token(ReserveNowCommand.Token.builder()
                        .uid("TOKEN-RSV-006")
                        .type("RFID")
                        .build())
                .expiryDate(Instant.now().minus(1, ChronoUnit.HOURS)) // Past date
                .reservationId(UUID.randomUUID().toString())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<ReserveNowCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/RESERVE_NOW",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.REJECTED);
    }
}

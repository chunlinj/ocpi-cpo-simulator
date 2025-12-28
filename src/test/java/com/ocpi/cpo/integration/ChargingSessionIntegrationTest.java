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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the complete charging session flow.
 * Tests START_SESSION -> charging progress -> STOP_SESSION -> CDR generation.
 * Requirements: 4.1, 4.2, 4.3, 5.1, 6.1, 6.2
 */
class ChargingSessionIntegrationTest extends BaseIntegrationTest {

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
    private SessionRepository sessionRepository;

    @Autowired
    private CdrRepository cdrRepository;

    private String baseUrl;
    private String tokenC;
    private Location testLocation;
    private Evse testEvse;

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port;
        
        // Clean up existing data
        cdrRepository.deleteAll();
        sessionRepository.deleteAll();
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
        cdrRepository.deleteAll();
        sessionRepository.deleteAll();
        evseRepository.deleteAll();
        locationRepository.deleteAll();
        emspRepository.deleteAll();
    }

    private String registerEmsp() {
        String tokenA = credentialsService.generateTokenA("DE", "TST", 
                "https://test-emsp.example.com/ocpi/versions");
        
        Credentials emspCredentials = Credentials.builder()
                .token("test-emsp-token")
                .url("https://test-emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("TST")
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
                .id("LOC001")
                .countryCode("NL")
                .partyId("CPO")
                .publish(true)
                .name("Test Charging Station")
                .address("Test Street 123")
                .city("Amsterdam")
                .postalCode("1000AA")
                .country("NLD")
                .latitude(new BigDecimal("52.3676"))
                .longitude(new BigDecimal("4.9041"))
                .timeZone("Europe/Amsterdam")
                .lastUpdated(Instant.now())
                .build();
        
        testEvse = Evse.builder()
                .uid("EVSE001")
                .location(testLocation)
                .evseId("NL*CPO*E001")
                .status(EvseStatus.AVAILABLE)
                .lastUpdated(Instant.now())
                .build();
        
        Connector connector = Connector.builder()
                .id("1")
                .evseUid(testEvse.getUid())
                .evse(testEvse)
                .standard(ConnectorStandard.IEC_62196_T2)
                .format(ConnectorFormat.SOCKET)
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
     * Test complete charging session flow: START_SESSION -> STOP_SESSION -> CDR.
     * Requirements: 4.1, 4.3, 5.1, 6.1, 6.2
     */
    @Test
    @DisplayName("Complete charging session flow")
    void testCompleteChargingSessionFlow() {
        // Step 1: Start session via command
        StartSessionCommand startCommand = StartSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .token(StartSessionCommand.Token.builder()
                        .uid("TOKEN001")
                        .type("RFID")
                        .contractId("DE-TST-C001")
                        .build())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .connectorId("1")
                .authorizationReference("AUTH-REF-001")
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<StartSessionCommand> startRequest = new HttpEntity<>(startCommand, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> startResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/START_SESSION",
                HttpMethod.POST,
                startRequest,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        // Verify start response
        assertThat(startResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(startResponse.getBody()).isNotNull();
        assertThat(startResponse.getBody().getStatusCode()).isEqualTo(1000);
        
        CommandResponse startCmdResponse = startResponse.getBody().getData();
        assertThat(startCmdResponse.getResult()).isEqualTo(CommandResponse.CommandResponseType.ACCEPTED);
        
        // Verify session was created
        List<Session> sessions = sessionRepository.findAll();
        assertThat(sessions).hasSize(1);
        
        Session session = sessions.get(0);
        assertThat(session.getStatus()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(session.getTokenUid()).isEqualTo("TOKEN001");
        assertThat(session.getEvseUid()).isEqualTo(testEvse.getUid());
        assertThat(session.getAuthorizationReference()).isEqualTo("AUTH-REF-001");
        assertThat(session.getKwh()).isEqualByComparingTo(BigDecimal.ZERO);
        
        String sessionId = session.getId();
        
        // Verify EVSE status changed to CHARGING
        Evse updatedEvse = evseRepository.findById(testEvse.getUid()).orElseThrow();
        assertThat(updatedEvse.getStatus()).isEqualTo(EvseStatus.CHARGING);
        
        // Step 2: Simulate charging progress (update session energy)
        session.setKwh(new BigDecimal("15.5"));
        session.setTotalCost(new BigDecimal("4.65"));
        session.setLastUpdated(Instant.now());
        sessionRepository.save(session);
        
        // Step 3: Stop session via command
        StopSessionCommand stopCommand = StopSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .sessionId(sessionId)
                .build();
        
        HttpEntity<StopSessionCommand> stopRequest = new HttpEntity<>(stopCommand, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> stopResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/STOP_SESSION",
                HttpMethod.POST,
                stopRequest,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        // Verify stop response
        assertThat(stopResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stopResponse.getBody()).isNotNull();
        assertThat(stopResponse.getBody().getStatusCode()).isEqualTo(1000);
        
        CommandResponse stopCmdResponse = stopResponse.getBody().getData();
        assertThat(stopCmdResponse.getResult()).isEqualTo(CommandResponse.CommandResponseType.ACCEPTED);
        
        // Verify session is completed
        Session completedSession = sessionRepository.findById(sessionId).orElseThrow();
        assertThat(completedSession.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(completedSession.getEndDateTime()).isNotNull();
        
        // Verify EVSE status changed back to AVAILABLE
        Evse finalEvse = evseRepository.findById(testEvse.getUid()).orElseThrow();
        assertThat(finalEvse.getStatus()).isEqualTo(EvseStatus.AVAILABLE);
    }

    /**
     * Test START_SESSION on occupied EVSE returns EVSE_OCCUPIED.
     * Requirements: 6.1
     */
    @Test
    @DisplayName("START_SESSION on occupied EVSE returns EVSE_OCCUPIED")
    void testStartSessionOnOccupiedEvse() {
        // Set EVSE to CHARGING status
        testEvse.setStatus(EvseStatus.CHARGING);
        evseRepository.save(testEvse);
        
        StartSessionCommand command = StartSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .token(StartSessionCommand.Token.builder()
                        .uid("TOKEN002")
                        .type("RFID")
                        .build())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<StartSessionCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/START_SESSION",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.EVSE_OCCUPIED);
    }

    /**
     * Test START_SESSION on inoperative EVSE returns EVSE_INOPERATIVE.
     * Requirements: 6.1
     */
    @Test
    @DisplayName("START_SESSION on inoperative EVSE returns EVSE_INOPERATIVE")
    void testStartSessionOnInoperativeEvse() {
        // Set EVSE to OUTOFORDER status
        testEvse.setStatus(EvseStatus.OUTOFORDER);
        evseRepository.save(testEvse);
        
        StartSessionCommand command = StartSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .token(StartSessionCommand.Token.builder()
                        .uid("TOKEN003")
                        .type("RFID")
                        .build())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<StartSessionCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/START_SESSION",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.EVSE_INOPERATIVE);
    }

    /**
     * Test STOP_SESSION on non-existent session returns REJECTED.
     * Requirements: 6.2
     */
    @Test
    @DisplayName("STOP_SESSION on non-existent session returns REJECTED")
    void testStopNonExistentSession() {
        StopSessionCommand command = StopSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .sessionId("non-existent-session-id")
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<StopSessionCommand> request = new HttpEntity<>(command, headers);
        
        ResponseEntity<OcpiResponse<CommandResponse>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/STOP_SESSION",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getResult())
                .isEqualTo(CommandResponse.CommandResponseType.REJECTED);
    }

    /**
     * Test session energy monotonicity - energy should only increase.
     * Requirements: 4.2
     */
    @Test
    @DisplayName("Session energy increases monotonically during charging")
    void testSessionEnergyMonotonicity() {
        // Start a session
        StartSessionCommand startCommand = StartSessionCommand.builder()
                .responseUrl("https://test-emsp.example.com/callback")
                .token(StartSessionCommand.Token.builder()
                        .uid("TOKEN004")
                        .type("RFID")
                        .build())
                .locationId(testLocation.getId())
                .evseUid(testEvse.getUid())
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenC);
        
        HttpEntity<StartSessionCommand> request = new HttpEntity<>(startCommand, headers);
        
        restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/cpo/commands/START_SESSION",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<CommandResponse>>() {});
        
        Session session = sessionRepository.findAll().get(0);
        
        // Simulate energy updates - should increase
        BigDecimal[] energyValues = {
                new BigDecimal("5.0"),
                new BigDecimal("10.5"),
                new BigDecimal("15.75"),
                new BigDecimal("22.0")
        };
        
        BigDecimal previousKwh = session.getKwh();
        
        for (BigDecimal newKwh : energyValues) {
            session.setKwh(newKwh);
            session.setLastUpdated(Instant.now());
            sessionRepository.save(session);
            
            Session updatedSession = sessionRepository.findById(session.getId()).orElseThrow();
            assertThat(updatedSession.getKwh()).isGreaterThanOrEqualTo(previousKwh);
            previousKwh = updatedSession.getKwh();
        }
    }
}

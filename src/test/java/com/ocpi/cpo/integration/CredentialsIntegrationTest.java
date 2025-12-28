package com.ocpi.cpo.integration;

import com.ocpi.cpo.dto.Credentials;
import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.CpoConfig;
import com.ocpi.cpo.entity.EmspStatus;
import com.ocpi.cpo.entity.RegisteredEmsp;
import com.ocpi.cpo.repository.CpoConfigRepository;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import com.ocpi.cpo.service.CredentialsService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the complete credentials registration and update flow.
 * Tests the full OCPI credentials exchange process.
 * Requirements: 1.1, 1.3, 1.4
 */
class CredentialsIntegrationTest extends BaseIntegrationTest {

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

    private String baseUrl;

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port;
        
        // Clean up any existing data
        emspRepository.deleteAll();
        cpoConfigRepository.deleteAll();
        
        // Create CPO config
        CpoConfig cpoConfig = CpoConfig.builder()
                .countryCode("NL")
                .partyId("CPO")
                .businessName("Test CPO")
                .website("https://cpo.example.com")
                .build();
        cpoConfigRepository.save(cpoConfig);
    }

    @AfterEach
    void tearDown() {
        emspRepository.deleteAll();
    }

    /**
     * Test complete credentials registration flow.
     * Requirements: 1.1, 1.3
     */
    @Test
    @DisplayName("Complete credentials registration flow")
    void testCredentialsRegistrationFlow() {
        // Step 1: Generate token_a for eMSP registration
        String tokenA = credentialsService.generateTokenA("DE", "EMS", 
                "https://emsp.example.com/ocpi/versions");
        
        assertThat(tokenA).isNotNull().isNotEmpty();
        
        // Verify eMSP is in PENDING status
        Optional<RegisteredEmsp> pendingEmsp = emspRepository.findByTokenA(tokenA);
        assertThat(pendingEmsp).isPresent();
        assertThat(pendingEmsp.get().getStatus()).isEqualTo(EmspStatus.PENDING);
        
        // Step 2: eMSP registers with CPO using token_a
        Credentials emspCredentials = Credentials.builder()
                .token("emsp-token-12345")
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("EMS")
                        .countryCode("DE")
                        .businessDetails(Credentials.BusinessDetails.builder()
                                .name("Test eMSP")
                                .website("https://emsp.example.com")
                                .build())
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
        
        // Verify response
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatusCode()).isEqualTo(1000);
        
        Credentials cpoCredentials = response.getBody().getData();
        assertThat(cpoCredentials).isNotNull();
        assertThat(cpoCredentials.getToken()).isNotNull().isNotEmpty();
        assertThat(cpoCredentials.getUrl()).contains("/ocpi/versions");
        assertThat(cpoCredentials.getRoles()).hasSize(1);
        assertThat(cpoCredentials.getRoles().get(0).getRole()).isEqualTo("CPO");
        
        String tokenC = cpoCredentials.getToken();
        
        // Step 3: Verify eMSP is now REGISTERED
        Optional<RegisteredEmsp> registeredEmsp = emspRepository.findByTokenC(tokenC);
        assertThat(registeredEmsp).isPresent();
        assertThat(registeredEmsp.get().getStatus()).isEqualTo(EmspStatus.REGISTERED);
        assertThat(registeredEmsp.get().getEmspToken()).isEqualTo("emsp-token-12345");
        assertThat(registeredEmsp.get().getTokenA()).isNull(); // token_a should be invalidated
        
        // Step 4: Verify token_a no longer works
        Optional<RegisteredEmsp> byOldToken = emspRepository.findByTokenA(tokenA);
        assertThat(byOldToken).isEmpty();
    }

    /**
     * Test credentials update flow.
     * Requirements: 1.3, 1.4
     */
    @Test
    @DisplayName("Credentials update flow")
    void testCredentialsUpdateFlow() {
        // First, register an eMSP
        String tokenA = credentialsService.generateTokenA("FR", "FRE", 
                "https://french-emsp.example.com/ocpi/versions");
        
        Credentials initialCredentials = Credentials.builder()
                .token("initial-emsp-token")
                .url("https://french-emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("FRE")
                        .countryCode("FR")
                        .businessDetails(Credentials.BusinessDetails.builder()
                                .name("French eMSP")
                                .build())
                        .build()))
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenA);
        
        HttpEntity<Credentials> registerRequest = new HttpEntity<>(initialCredentials, headers);
        
        ResponseEntity<OcpiResponse<Credentials>> registerResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.POST,
                registerRequest,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        assertThat(registerResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        String initialTokenC = registerResponse.getBody().getData().getToken();
        
        // Now update credentials
        Credentials updatedCredentials = Credentials.builder()
                .token("updated-emsp-token")
                .url("https://french-emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("FRE")
                        .countryCode("FR")
                        .businessDetails(Credentials.BusinessDetails.builder()
                                .name("French eMSP Updated")
                                .build())
                        .build()))
                .build();
        
        HttpHeaders updateHeaders = new HttpHeaders();
        updateHeaders.setContentType(MediaType.APPLICATION_JSON);
        updateHeaders.set("Authorization", "Token " + initialTokenC);
        
        HttpEntity<Credentials> updateRequest = new HttpEntity<>(updatedCredentials, updateHeaders);
        
        ResponseEntity<OcpiResponse<Credentials>> updateResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.PUT,
                updateRequest,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        // Verify update response
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResponse.getBody()).isNotNull();
        assertThat(updateResponse.getBody().getStatusCode()).isEqualTo(1000);
        
        String newTokenC = updateResponse.getBody().getData().getToken();
        assertThat(newTokenC).isNotEqualTo(initialTokenC);
        
        // Verify eMSP is updated
        Optional<RegisteredEmsp> updatedEmsp = emspRepository.findByTokenC(newTokenC);
        assertThat(updatedEmsp).isPresent();
        assertThat(updatedEmsp.get().getEmspToken()).isEqualTo("updated-emsp-token");
        
        // Verify old token_c no longer works
        Optional<RegisteredEmsp> byOldTokenC = emspRepository.findByTokenC(initialTokenC);
        assertThat(byOldTokenC).isEmpty();
    }

    /**
     * Test credentials deletion flow.
     * Requirements: 1.4
     */
    @Test
    @DisplayName("Credentials deletion flow")
    void testCredentialsDeletionFlow() {
        // First, register an eMSP
        String tokenA = credentialsService.generateTokenA("IT", "ITE", 
                "https://italian-emsp.example.com/ocpi/versions");
        
        Credentials emspCredentials = Credentials.builder()
                .token("italian-emsp-token")
                .url("https://italian-emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("ITE")
                        .countryCode("IT")
                        .build()))
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + tokenA);
        
        HttpEntity<Credentials> registerRequest = new HttpEntity<>(emspCredentials, headers);
        
        ResponseEntity<OcpiResponse<Credentials>> registerResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.POST,
                registerRequest,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        String tokenC = registerResponse.getBody().getData().getToken();
        
        // Verify eMSP exists
        assertThat(emspRepository.findByTokenC(tokenC)).isPresent();
        
        // Delete credentials
        HttpHeaders deleteHeaders = new HttpHeaders();
        deleteHeaders.set("Authorization", "Token " + tokenC);
        
        HttpEntity<Void> deleteRequest = new HttpEntity<>(deleteHeaders);
        
        ResponseEntity<OcpiResponse<Void>> deleteResponse = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.DELETE,
                deleteRequest,
                new ParameterizedTypeReference<OcpiResponse<Void>>() {});
        
        // Verify deletion
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(deleteResponse.getBody()).isNotNull();
        assertThat(deleteResponse.getBody().getStatusCode()).isEqualTo(1000);
        
        // Verify eMSP is removed
        assertThat(emspRepository.findByTokenC(tokenC)).isEmpty();
        assertThat(emspRepository.findByCountryCodeAndPartyId("IT", "ITE")).isEmpty();
    }

    /**
     * Test unauthorized access without token.
     * Requirements: 1.2
     */
    @Test
    @DisplayName("Unauthorized access without token returns 401")
    void testUnauthorizedAccessWithoutToken() {
        Credentials emspCredentials = Credentials.builder()
                .token("some-token")
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("TST")
                        .countryCode("XX")
                        .build()))
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        // No Authorization header
        
        HttpEntity<Credentials> request = new HttpEntity<>(emspCredentials, headers);
        
        ResponseEntity<OcpiResponse<Credentials>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Test unauthorized access with invalid token.
     * Requirements: 1.2
     */
    @Test
    @DisplayName("Unauthorized access with invalid token returns 401")
    void testUnauthorizedAccessWithInvalidToken() {
        Credentials emspCredentials = Credentials.builder()
                .token("some-token")
                .url("https://emsp.example.com/ocpi/versions")
                .roles(List.of(Credentials.CredentialsRole.builder()
                        .role("EMSP")
                        .partyId("TST")
                        .countryCode("XX")
                        .build()))
                .build();
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token invalid-token-12345");
        
        HttpEntity<Credentials> request = new HttpEntity<>(emspCredentials, headers);
        
        ResponseEntity<OcpiResponse<Credentials>> response = restTemplate.exchange(
                baseUrl + "/ocpi/2.2.1/credentials",
                HttpMethod.POST,
                request,
                new ParameterizedTypeReference<OcpiResponse<Credentials>>() {});
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}

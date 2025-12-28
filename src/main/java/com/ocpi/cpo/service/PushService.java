package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.CommandResult;
import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Service for pushing OCPI data to registered eMSPs.
 * Uses WebClient for async HTTP requests.
 * Requirements: 3.3, 4.1, 5.2, 6.7
 */
@Service
@Slf4j
public class PushService {

    private final RegisteredEmspRepository emspRepository;
    private final WebClient webClient;

    /** Default timeout for push requests in seconds */
    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    /** OCPI module identifiers */
    private static final String MODULE_LOCATIONS = "locations";
    private static final String MODULE_SESSIONS = "sessions";
    private static final String MODULE_CDRS = "cdrs";

    public PushService(RegisteredEmspRepository emspRepository, WebClient.Builder webClientBuilder) {
        this.emspRepository = emspRepository;
        this.webClient = webClientBuilder
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * Push a location update to all registered eMSPs.
     * Requirements: 3.3
     *
     * @param location The location to push
     * @return CompletableFuture that completes when all pushes are done
     */
    public CompletableFuture<Void> pushLocation(Location location) {
        log.info("Pushing location {} to all registered eMSPs", location.getId());
        return pushToAllEmsps(MODULE_LOCATIONS, location, buildLocationPath(location));
    }

    /**
     * Push a location update to a specific eMSP.
     * Requirements: 3.3
     *
     * @param emspId The eMSP ID (country_code + party_id)
     * @param location The location to push
     * @return CompletableFuture that completes when push is done
     */
    public CompletableFuture<Void> pushLocation(String emspId, Location location) {
        log.info("Pushing location {} to eMSP {}", location.getId(), emspId);
        return pushToEmsp(emspId, MODULE_LOCATIONS, location, buildLocationPath(location));
    }

    /**
     * Push a session update to all registered eMSPs.
     * Requirements: 4.1
     *
     * @param session The session to push
     * @return CompletableFuture that completes when all pushes are done
     */
    public CompletableFuture<Void> pushSession(Session session) {
        log.info("Pushing session {} to all registered eMSPs", session.getId());
        return pushToAllEmsps(MODULE_SESSIONS, session, buildSessionPath(session));
    }

    /**
     * Push a session update to a specific eMSP.
     * Requirements: 4.1
     *
     * @param emspId The eMSP ID (country_code + party_id)
     * @param session The session to push
     * @return CompletableFuture that completes when push is done
     */
    public CompletableFuture<Void> pushSession(String emspId, Session session) {
        log.info("Pushing session {} to eMSP {}", session.getId(), emspId);
        return pushToEmsp(emspId, MODULE_SESSIONS, session, buildSessionPath(session));
    }

    /**
     * Push a CDR to all registered eMSPs.
     * Requirements: 5.2
     *
     * @param cdr The CDR to push
     * @return CompletableFuture that completes when all pushes are done
     */
    public CompletableFuture<Void> pushCdr(Cdr cdr) {
        log.info("Pushing CDR {} to all registered eMSPs", cdr.getId());
        return pushToAllEmsps(MODULE_CDRS, cdr, null);
    }

    /**
     * Push a CDR to a specific eMSP.
     * Requirements: 5.2
     *
     * @param emspId The eMSP ID (country_code + party_id)
     * @param cdr The CDR to push
     * @return CompletableFuture that completes when push is done
     */
    public CompletableFuture<Void> pushCdr(String emspId, Cdr cdr) {
        log.info("Pushing CDR {} to eMSP {}", cdr.getId(), emspId);
        return pushToEmsp(emspId, MODULE_CDRS, cdr, null);
    }

    /**
     * Send async command callback to eMSP.
     * Requirements: 6.7
     *
     * @param callbackUrl The callback URL provided by eMSP
     * @param result The command execution result
     * @return CompletableFuture that completes when callback is sent
     */
    public CompletableFuture<Void> sendCommandCallback(String callbackUrl, CommandResult result) {
        log.info("Sending command callback to {}", callbackUrl);
        
        if (callbackUrl == null || callbackUrl.isEmpty()) {
            log.warn("No callback URL provided, skipping callback");
            return CompletableFuture.completedFuture(null);
        }

        return webClient.post()
                .uri(callbackUrl)
                .bodyValue(result)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
                .doOnSuccess(response -> log.info("Command callback sent successfully to {}", callbackUrl))
                .doOnError(error -> log.error("Failed to send command callback to {}: {}", 
                        callbackUrl, error.getMessage()))
                .onErrorResume(error -> {
                    log.warn("Command callback failed, continuing: {}", error.getMessage());
                    return Mono.empty();
                })
                .then()
                .toFuture();
    }

    /**
     * Send async command callback with eMSP token authentication.
     * Requirements: 6.7
     *
     * @param callbackUrl The callback URL provided by eMSP
     * @param emspToken The token to use for authentication
     * @param result The command execution result
     * @return CompletableFuture that completes when callback is sent
     */
    public CompletableFuture<Void> sendCommandCallback(String callbackUrl, String emspToken, CommandResult result) {
        log.info("Sending authenticated command callback to {}", callbackUrl);
        
        if (callbackUrl == null || callbackUrl.isEmpty()) {
            log.warn("No callback URL provided, skipping callback");
            return CompletableFuture.completedFuture(null);
        }

        return webClient.post()
                .uri(callbackUrl)
                .header(HttpHeaders.AUTHORIZATION, "Token " + emspToken)
                .bodyValue(result)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
                .doOnSuccess(response -> log.info("Command callback sent successfully to {}", callbackUrl))
                .doOnError(error -> log.error("Failed to send command callback to {}: {}", 
                        callbackUrl, error.getMessage()))
                .onErrorResume(error -> {
                    log.warn("Command callback failed, continuing: {}", error.getMessage());
                    return Mono.empty();
                })
                .then()
                .toFuture();
    }

    /**
     * Push data to all registered eMSPs.
     */
    private <T> CompletableFuture<Void> pushToAllEmsps(String moduleId, T data, String resourcePath) {
        List<RegisteredEmsp> emsps = emspRepository.findAll().stream()
                .filter(emsp -> emsp.getStatus() == EmspStatus.REGISTERED)
                .toList();

        if (emsps.isEmpty()) {
            log.debug("No registered eMSPs to push to");
            return CompletableFuture.completedFuture(null);
        }

        CompletableFuture<?>[] futures = emsps.stream()
                .map(emsp -> pushToEmspInternal(emsp, moduleId, data, resourcePath))
                .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(futures);
    }

    /**
     * Push data to a specific eMSP by ID.
     */
    private <T> CompletableFuture<Void> pushToEmsp(String emspId, String moduleId, T data, String resourcePath) {
        // Parse emspId (format: "CC-PPP" or "CCPPP")
        String countryCode;
        String partyId;
        
        if (emspId.contains("-")) {
            String[] parts = emspId.split("-");
            countryCode = parts[0];
            partyId = parts[1];
        } else if (emspId.length() >= 5) {
            countryCode = emspId.substring(0, 2);
            partyId = emspId.substring(2);
        } else {
            log.warn("Invalid eMSP ID format: {}", emspId);
            return CompletableFuture.completedFuture(null);
        }

        Optional<RegisteredEmsp> emspOpt = emspRepository.findByCountryCodeAndPartyId(countryCode, partyId);
        
        if (emspOpt.isEmpty()) {
            log.warn("eMSP not found: {}", emspId);
            return CompletableFuture.completedFuture(null);
        }

        RegisteredEmsp emsp = emspOpt.get();
        if (emsp.getStatus() != EmspStatus.REGISTERED) {
            log.warn("eMSP {} is not registered (status: {})", emspId, emsp.getStatus());
            return CompletableFuture.completedFuture(null);
        }

        return pushToEmspInternal(emsp, moduleId, data, resourcePath);
    }

    /**
     * Internal method to push data to an eMSP.
     */
    private <T> CompletableFuture<Void> pushToEmspInternal(RegisteredEmsp emsp, String moduleId, 
                                                           T data, String resourcePath) {
        // Find the endpoint for this module
        Optional<EmspEndpoint> endpointOpt = emsp.getEndpoints().stream()
                .filter(ep -> ep.getModuleId().equals(moduleId))
                .findFirst();

        if (endpointOpt.isEmpty()) {
            log.warn("No {} endpoint found for eMSP {}-{}", moduleId, 
                    emsp.getCountryCode(), emsp.getPartyId());
            return CompletableFuture.completedFuture(null);
        }

        String baseUrl = endpointOpt.get().getUrl();
        String fullUrl = resourcePath != null ? baseUrl + resourcePath : baseUrl;
        String emspToken = emsp.getEmspToken();

        // Use PUT for locations and sessions (update), POST for CDRs (create)
        boolean isPost = MODULE_CDRS.equals(moduleId);

        WebClient.RequestBodySpec request;
        if (isPost) {
            request = webClient.post().uri(fullUrl);
        } else {
            request = webClient.put().uri(fullUrl);
        }

        if (emspToken != null && !emspToken.isEmpty()) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Token " + emspToken);
        }

        return request
                .bodyValue(OcpiResponse.success(data))
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
                .doOnSuccess(response -> log.info("Successfully pushed {} to eMSP {}-{}", 
                        moduleId, emsp.getCountryCode(), emsp.getPartyId()))
                .doOnError(error -> log.error("Failed to push {} to eMSP {}-{}: {}", 
                        moduleId, emsp.getCountryCode(), emsp.getPartyId(), error.getMessage()))
                .onErrorResume(error -> {
                    log.warn("Push failed, continuing: {}", error.getMessage());
                    return Mono.empty();
                })
                .then()
                .toFuture();
    }

    /**
     * Build the resource path for a location.
     * Format: /{country_code}/{party_id}/{location_id}
     */
    private String buildLocationPath(Location location) {
        return String.format("/%s/%s/%s", 
                location.getCountryCode(), 
                location.getPartyId(), 
                location.getId());
    }

    /**
     * Build the resource path for a session.
     * Format: /{country_code}/{party_id}/{session_id}
     */
    private String buildSessionPath(Session session) {
        return String.format("/%s/%s/%s", 
                session.getCountryCode(), 
                session.getPartyId(), 
                session.getId());
    }
}

package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.Credentials;
import com.ocpi.cpo.entity.CpoConfig;
import com.ocpi.cpo.entity.EmspStatus;
import com.ocpi.cpo.entity.OnlineToken;
import com.ocpi.cpo.entity.RegisteredEmsp;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.exception.UnauthorizedException;
import com.ocpi.cpo.repository.CpoConfigRepository;
import com.ocpi.cpo.repository.OnlineTokenRepository;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Service for managing OCPI credentials.
 * Requirements: 1.1, 1.3, 1.4
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CredentialsService {

    private static final String CPO_ROLE = "CPO";
    private static final int TOKEN_LENGTH = 64;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RegisteredEmspRepository emspRepository;
    private final OnlineTokenRepository onlineTokenRepository;
    private final CpoConfigRepository cpoConfigRepository;

    /**
     * Get CPO credentials to return to eMSP.
     * Requirements: 1.1
     */
    public Credentials getCpoCredentials(String baseUrl) {
        CpoConfig cpoConfig = getCpoConfig();
        
        return buildCpoCredentials(cpoConfig, baseUrl, null);
    }

    /**
     * Register a new eMSP (POST /credentials).
     * Validates online token (token_a), stores eMSP info, generates token_c.
     * Requirements: 1.1, 1.3
     */
    @Transactional
    public Credentials registerCredentials(String authToken, Credentials emspCredentials, String baseUrl) {
        log.info("Registering new eMSP with online token");
        
        // First, try to find an existing eMSP by token_a (legacy support)
        Optional<RegisteredEmsp> existingEmsp = emspRepository.findByTokenA(authToken);
        if (existingEmsp.isPresent()) {
            return registerWithExistingEmsp(existingEmsp.get(), emspCredentials, baseUrl);
        }
        
        // Otherwise, validate against online_tokens table
        OnlineToken onlineToken = onlineTokenRepository.findByToken(authToken)
                .orElseThrow(() -> UnauthorizedException.invalidToken());
        
        if (!onlineToken.isValid()) {
            throw UnauthorizedException.invalidToken();
        }
        
        // Extract eMSP info from credentials
        if (emspCredentials.getRoles() == null || emspCredentials.getRoles().isEmpty()) {
            throw new OcpiClientException("Credentials must contain at least one role", 2001);
        }
        
        Credentials.CredentialsRole role = emspCredentials.getRoles().get(0);
        String countryCode = role.getCountryCode();
        String partyId = role.getPartyId();
        
        // Check if eMSP already exists
        Optional<RegisteredEmsp> existing = emspRepository.findByCountryCodeAndPartyId(countryCode, partyId);
        if (existing.isPresent() && existing.get().getStatus() == EmspStatus.REGISTERED) {
            throw new OcpiClientException("eMSP is already registered", 2001);
        }
        
        // Generate new token_c for eMSP to use
        String tokenC = generateToken();
        
        // Create or update eMSP
        RegisteredEmsp emsp = existing.orElse(RegisteredEmsp.builder()
                .countryCode(countryCode)
                .partyId(partyId)
                .status(EmspStatus.PENDING)
                .build());
        
        updateEmspFromCredentials(emsp, emspCredentials);
        emsp.setTokenC(tokenC);
        emsp.setEmspToken(emspCredentials.getToken());
        emsp.setStatus(EmspStatus.REGISTERED);
        emsp.setUpdatedAt(Instant.now());
        
        emspRepository.save(emsp);
        
        // Mark online token as used
        onlineToken.markAsUsed(emsp);
        onlineTokenRepository.save(onlineToken);
        
        log.info("eMSP {} {} registered successfully using online token", countryCode, partyId);
        
        // Return CPO credentials with the new token_c
        CpoConfig cpoConfig = getCpoConfig();
        return buildCpoCredentials(cpoConfig, baseUrl, tokenC);
    }
    
    /**
     * Register with an existing pending eMSP (legacy token_a flow).
     */
    private Credentials registerWithExistingEmsp(RegisteredEmsp emsp, Credentials emspCredentials, String baseUrl) {
        if (emsp.getStatus() != EmspStatus.PENDING) {
            throw new OcpiClientException("eMSP is already registered", 2001);
        }
        
        // Generate new token_c for eMSP to use
        String tokenC = generateToken();
        
        // Update eMSP with credentials from request
        updateEmspFromCredentials(emsp, emspCredentials);
        emsp.setTokenC(tokenC);
        emsp.setEmspToken(emspCredentials.getToken());
        emsp.setTokenA(null); // Invalidate token_a after registration
        emsp.setStatus(EmspStatus.REGISTERED);
        emsp.setUpdatedAt(Instant.now());
        
        emspRepository.save(emsp);
        
        log.info("eMSP {} {} registered successfully (legacy flow)", emsp.getCountryCode(), emsp.getPartyId());
        
        // Return CPO credentials with the new token_c
        CpoConfig cpoConfig = getCpoConfig();
        return buildCpoCredentials(cpoConfig, baseUrl, tokenC);
    }

    /**
     * Update eMSP credentials (PUT /credentials).
     * Updates emsp_token, generates new token_c.
     * Requirements: 1.3, 1.4
     */
    @Transactional
    public Credentials updateCredentials(String authToken, Credentials emspCredentials, String baseUrl) {
        log.info("Updating eMSP credentials");
        
        // Find eMSP by current token_c
        RegisteredEmsp emsp = emspRepository.findByTokenC(authToken)
                .orElseThrow(() -> UnauthorizedException.invalidToken());
        
        if (emsp.getStatus() == EmspStatus.SUSPENDED) {
            throw new OcpiClientException("eMSP account is suspended", 2001);
        }
        
        // Generate new token_c
        String newTokenC = generateToken();
        
        // Update eMSP credentials
        updateEmspFromCredentials(emsp, emspCredentials);
        emsp.setTokenC(newTokenC);
        emsp.setEmspToken(emspCredentials.getToken());
        emsp.setUpdatedAt(Instant.now());
        
        emspRepository.save(emsp);
        
        log.info("eMSP {} {} credentials updated", emsp.getCountryCode(), emsp.getPartyId());
        
        // Return CPO credentials with the new token_c
        CpoConfig cpoConfig = getCpoConfig();
        return buildCpoCredentials(cpoConfig, baseUrl, newTokenC);
    }

    /**
     * Delete eMSP registration (DELETE /credentials).
     * Requirements: 1.4
     */
    @Transactional
    public void deleteCredentials(String authToken) {
        log.info("Deleting eMSP credentials");
        
        RegisteredEmsp emsp = emspRepository.findByTokenC(authToken)
                .orElseThrow(() -> UnauthorizedException.invalidToken());
        
        emspRepository.delete(emsp);
        
        log.info("eMSP {} {} deleted", emsp.getCountryCode(), emsp.getPartyId());
    }

    /**
     * Generate initial token_a for new eMSP registration.
     * Requirements: 1.1
     */
    @Transactional
    public String generateTokenA(String countryCode, String partyId, String versionsUrl) {
        log.info("Generating token_a for {} {}", countryCode, partyId);
        
        // Check if eMSP already exists
        Optional<RegisteredEmsp> existing = emspRepository.findByCountryCodeAndPartyId(countryCode, partyId);
        if (existing.isPresent()) {
            RegisteredEmsp emsp = existing.get();
            if (emsp.getStatus() == EmspStatus.REGISTERED) {
                throw new OcpiClientException("eMSP is already registered", 2001);
            }
            // If pending, regenerate token_a
            String tokenA = generateToken();
            emsp.setTokenA(tokenA);
            emsp.setVersionsUrl(versionsUrl);
            emsp.setUpdatedAt(Instant.now());
            emspRepository.save(emsp);
            return tokenA;
        }
        
        // Create new pending eMSP
        String tokenA = generateToken();
        RegisteredEmsp emsp = RegisteredEmsp.builder()
                .countryCode(countryCode)
                .partyId(partyId)
                .tokenA(tokenA)
                .versionsUrl(versionsUrl)
                .status(EmspStatus.PENDING)
                .build();
        
        emspRepository.save(emsp);
        
        return tokenA;
    }

    /**
     * Validate a token and return the associated eMSP.
     */
    public Optional<RegisteredEmsp> validateToken(String token) {
        return emspRepository.findByTokenC(token);
    }

    /**
     * Generate a secure random token.
     */
    private String generateToken() {
        byte[] bytes = new byte[TOKEN_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Get CPO configuration.
     */
    private CpoConfig getCpoConfig() {
        return cpoConfigRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new OcpiClientException("CPO configuration not found", 3000));
    }

    /**
     * Build CPO credentials response.
     */
    private Credentials buildCpoCredentials(CpoConfig cpoConfig, String baseUrl, String token) {
        Credentials.BusinessDetails businessDetails = Credentials.BusinessDetails.builder()
                .name(cpoConfig.getBusinessName())
                .website(cpoConfig.getWebsite())
                .build();
        
        if (cpoConfig.getLogoUrl() != null) {
            businessDetails.setLogo(Credentials.Image.builder()
                    .url(cpoConfig.getLogoUrl())
                    .category("OPERATOR")
                    .type("png")
                    .build());
        }
        
        Credentials.CredentialsRole role = Credentials.CredentialsRole.builder()
                .role(CPO_ROLE)
                .businessDetails(businessDetails)
                .partyId(cpoConfig.getPartyId())
                .countryCode(cpoConfig.getCountryCode())
                .build();
        
        return Credentials.builder()
                .token(token)
                .url(baseUrl + "/ocpi/versions")
                .roles(List.of(role))
                .build();
    }

    /**
     * Update eMSP entity from credentials request.
     */
    private void updateEmspFromCredentials(RegisteredEmsp emsp, Credentials credentials) {
        if (credentials.getRoles() != null && !credentials.getRoles().isEmpty()) {
            Credentials.CredentialsRole role = credentials.getRoles().get(0);
            emsp.setPartyId(role.getPartyId());
            emsp.setCountryCode(role.getCountryCode());
            if (role.getBusinessDetails() != null) {
                emsp.setBusinessName(role.getBusinessDetails().getName());
            }
        }
        
        if (credentials.getUrl() != null) {
            emsp.setVersionsUrl(credentials.getUrl());
        }
    }
}

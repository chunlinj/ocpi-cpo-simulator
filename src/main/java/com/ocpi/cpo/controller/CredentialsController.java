package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.Credentials;
import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.exception.UnauthorizedException;
import com.ocpi.cpo.service.CredentialsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * OCPI Credentials Controller.
 * Handles credential exchange between CPO and eMSP.
 * Requirements: 1.1, 1.3, 1.4
 */
@RestController
@RequestMapping("/ocpi/2.2.1/credentials")
@RequiredArgsConstructor
@Slf4j
public class CredentialsController {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Token ";

    private final CredentialsService credentialsService;

    /**
     * GET /ocpi/2.2.1/credentials - Get CPO credentials.
     * Returns the CPO's credentials information.
     * Requirements: 1.1
     */
    @GetMapping
    public ResponseEntity<OcpiResponse<Credentials>> getCredentials(HttpServletRequest request) {
        log.debug("GET /ocpi/2.2.1/credentials");
        
        String baseUrl = getBaseUrl(request);
        Credentials credentials = credentialsService.getCpoCredentials(baseUrl);
        
        return ResponseEntity.ok(OcpiResponse.success(credentials));
    }

    /**
     * POST /ocpi/2.2.1/credentials - Register eMSP credentials.
     * Used by eMSP to register with CPO using token_a.
     * Requirements: 1.1, 1.3
     */
    @PostMapping
    public ResponseEntity<OcpiResponse<Credentials>> registerCredentials(
            @RequestBody Credentials emspCredentials,
            HttpServletRequest request) {
        
        log.debug("POST /ocpi/2.2.1/credentials");
        
        String authToken = extractToken(request);
        String baseUrl = getBaseUrl(request);
        
        Credentials cpoCredentials = credentialsService.registerCredentials(authToken, emspCredentials, baseUrl);
        
        return ResponseEntity.ok(OcpiResponse.success(cpoCredentials));
    }

    /**
     * PUT /ocpi/2.2.1/credentials - Update eMSP credentials.
     * Used by eMSP to update their credentials and get a new token_c.
     * Requirements: 1.3, 1.4
     */
    @PutMapping
    public ResponseEntity<OcpiResponse<Credentials>> updateCredentials(
            @RequestBody Credentials emspCredentials,
            HttpServletRequest request) {
        
        log.debug("PUT /ocpi/2.2.1/credentials");
        
        String authToken = extractToken(request);
        String baseUrl = getBaseUrl(request);
        
        Credentials cpoCredentials = credentialsService.updateCredentials(authToken, emspCredentials, baseUrl);
        
        return ResponseEntity.ok(OcpiResponse.success(cpoCredentials));
    }

    /**
     * DELETE /ocpi/2.2.1/credentials - Delete eMSP registration.
     * Used by eMSP to unregister from CPO.
     * Requirements: 1.4
     */
    @DeleteMapping
    public ResponseEntity<OcpiResponse<Void>> deleteCredentials(HttpServletRequest request) {
        log.debug("DELETE /ocpi/2.2.1/credentials");
        
        String authToken = extractToken(request);
        credentialsService.deleteCredentials(authToken);
        
        return ResponseEntity.ok(OcpiResponse.success(null));
    }

    /**
     * Extract token from Authorization header.
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader(AUTHORIZATION_HEADER);
        
        if (authHeader == null || !authHeader.startsWith(TOKEN_PREFIX)) {
            throw UnauthorizedException.missingToken();
        }
        
        return authHeader.substring(TOKEN_PREFIX.length()).trim();
    }

    /**
     * Constructs the base URL from the request.
     */
    private String getBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int port = request.getServerPort();
        
        StringBuilder url = new StringBuilder();
        url.append(scheme).append("://").append(serverName);
        
        if ((scheme.equals("http") && port != 80) || (scheme.equals("https") && port != 443)) {
            url.append(":").append(port);
        }
        
        return url.toString();
    }
}

package com.ocpi.cpo.config;

import com.ocpi.cpo.entity.EmspStatus;
import com.ocpi.cpo.entity.OnlineToken;
import com.ocpi.cpo.entity.RegisteredEmsp;
import com.ocpi.cpo.repository.OnlineTokenRepository;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * OCPI Authentication Filter.
 * Validates the Authorization header for OCPI requests.
 * Requirements: 1.2
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OcpiAuthFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Token ";
    private static final String OCPI_ERROR_RESPONSE = """
            {"status_code":%d,"status_message":"%s","timestamp":"%s"}""";

    private final RegisteredEmspRepository emspRepository;
    private final OnlineTokenRepository onlineTokenRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, 
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        
        // Skip authentication for versions endpoint (public)
        if (isPublicEndpoint(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(AUTHORIZATION_HEADER);
        
        // Check if Authorization header is present
        if (authHeader == null || authHeader.isBlank()) {
            sendUnauthorizedResponse(response, "Missing Authorization header");
            return;
        }

        // Check if Authorization header has correct format
        if (!authHeader.startsWith(TOKEN_PREFIX)) {
            sendUnauthorizedResponse(response, "Invalid Authorization header format. Expected: Token <token>");
            return;
        }

        String token = authHeader.substring(TOKEN_PREFIX.length()).trim();
        
        if (token.isEmpty()) {
            sendUnauthorizedResponse(response, "Empty token in Authorization header");
            return;
        }

        // For credentials POST endpoint, validate token_a or online token (initial registration)
        if (isCredentialsPostEndpoint(path, request.getMethod())) {
            // First try legacy token_a in registered_emsp
            Optional<RegisteredEmsp> emspByTokenA = emspRepository.findByTokenA(token);
            if (emspByTokenA.isPresent()) {
                request.setAttribute("authenticatedEmsp", emspByTokenA.get());
                request.setAttribute("isTokenA", true);
                filterChain.doFilter(request, response);
                return;
            }
            
            // Then try online_tokens table
            Optional<OnlineToken> onlineToken = onlineTokenRepository.findByToken(token);
            if (onlineToken.isPresent() && onlineToken.get().isValid()) {
                request.setAttribute("onlineToken", onlineToken.get());
                request.setAttribute("isTokenA", true);
                filterChain.doFilter(request, response);
                return;
            }
        }

        // Validate token_c (normal authentication)
        Optional<RegisteredEmsp> emsp = emspRepository.findByTokenC(token);
        
        if (emsp.isEmpty()) {
            sendUnauthorizedResponse(response, "Invalid or expired token");
            return;
        }

        RegisteredEmsp registeredEmsp = emsp.get();
        
        // Check if eMSP is suspended
        if (registeredEmsp.getStatus() == EmspStatus.SUSPENDED) {
            sendUnauthorizedResponse(response, "eMSP account is suspended");
            return;
        }

        // Store authenticated eMSP in request for later use
        request.setAttribute("authenticatedEmsp", registeredEmsp);
        request.setAttribute("isTokenA", false);
        
        log.debug("Authenticated eMSP: {} {}", registeredEmsp.getCountryCode(), registeredEmsp.getPartyId());
        
        filterChain.doFilter(request, response);
    }

    /**
     * Check if the endpoint is public (no authentication required).
     */
    private boolean isPublicEndpoint(String path) {
        // Versions endpoint is public per OCPI spec
        // Admin endpoints are also public (for development/testing)
        return path.equals("/ocpi/versions") || path.equals("/ocpi/versions/")
                || path.startsWith("/admin/");
    }

    /**
     * Check if this is a credentials POST request (initial registration).
     */
    private boolean isCredentialsPostEndpoint(String path, String method) {
        return "POST".equalsIgnoreCase(method) && 
               (path.equals("/ocpi/2.2.1/credentials") || path.equals("/ocpi/2.2.1/credentials/"));
    }

    /**
     * Send 401 Unauthorized response with OCPI error format.
     */
    private void sendUnauthorizedResponse(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String errorResponse = String.format(OCPI_ERROR_RESPONSE, 2001, message, Instant.now().toString());
        response.getWriter().write(errorResponse);
        log.warn("Authentication failed: {}", message);
    }
}

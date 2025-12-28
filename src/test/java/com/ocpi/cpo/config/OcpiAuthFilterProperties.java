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
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.StringLength;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.*;

/**
 * Property-based tests for OcpiAuthFilter.
 * 
 * **Feature: ocpi-cpo-simulator, Property 2: Authentication Rejection for Invalid Tokens**
 * **Validates: Requirements 1.2**
 * 
 * For any HTTP request without a valid Authorization header (missing, malformed, or invalid token),
 * the system SHALL return HTTP 401 status code.
 */
class OcpiAuthFilterProperties {

    /**
     * Property: Requests without Authorization header are rejected with 401.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsWithoutAuthorizationHeaderAreRejected(
            @ForAll("protectedEndpoints") String path) throws Exception {
        
        // Create stub repositories that return empty for all queries
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", null);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for unauthorized requests";
        
        // Response should contain OCPI error format with status_code 2001
        String responseBody = response.getWrittenContent();
        assert responseBody.contains("\"status_code\":2001") : 
            "Response should contain OCPI status_code 2001";
        assert responseBody.contains("Missing Authorization header") : 
            "Response should indicate missing Authorization header";
    }

    /**
     * Property: Requests with empty Authorization header are rejected with 401.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsWithEmptyAuthorizationHeaderAreRejected(
            @ForAll("protectedEndpoints") String path,
            @ForAll("emptyOrBlankStrings") String emptyAuth) throws Exception {
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", emptyAuth);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for unauthorized requests";
    }

    /**
     * Property: Requests with malformed Authorization header (not starting with "Token ") are rejected.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsWithMalformedAuthorizationHeaderAreRejected(
            @ForAll("protectedEndpoints") String path,
            @ForAll("malformedAuthHeaders") String malformedAuth) throws Exception {
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", malformedAuth);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for unauthorized requests";
        
        // Response should indicate invalid format
        String responseBody = response.getWrittenContent();
        assert responseBody.contains("\"status_code\":2001") : 
            "Response should contain OCPI status_code 2001";
    }

    /**
     * Property: Requests with invalid/unknown tokens are rejected with 401.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsWithInvalidTokensAreRejected(
            @ForAll("protectedEndpoints") String path,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String invalidToken) throws Exception {
        
        // Repository returns empty for all token lookups
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", "Token " + invalidToken);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for unauthorized requests";
        
        // Response should indicate invalid token
        String responseBody = response.getWrittenContent();
        assert responseBody.contains("\"status_code\":2001") : 
            "Response should contain OCPI status_code 2001";
        assert responseBody.contains("Invalid or expired token") : 
            "Response should indicate invalid token";
    }

    /**
     * Property: Requests with "Token " prefix but empty token value are rejected.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsWithEmptyTokenValueAreRejected(
            @ForAll("protectedEndpoints") String path) throws Exception {
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", "Token ");
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for unauthorized requests";
    }

    /**
     * Property: Requests from suspended eMSPs are rejected with 401.
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void requestsFromSuspendedEmspAreRejected(
            @ForAll("protectedEndpoints") String path,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String validToken) throws Exception {
        
        // Create a suspended eMSP
        RegisteredEmsp suspendedEmsp = RegisteredEmsp.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("TST")
                .tokenC(validToken)
                .versionsUrl("https://example.com/ocpi/versions")
                .status(EmspStatus.SUSPENDED)
                .build();
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        stubRepo.addEmspByTokenC(validToken, suspendedEmsp);
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", "Token " + validToken);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Should return 401 Unauthorized
        assert response.getStatus() == 401 : 
            "Expected 401 but got " + response.getStatus();
        
        // Filter chain should NOT be called
        assert !chain.wasCalled() : 
            "Filter chain should not be called for suspended eMSP";
        
        // Response should indicate suspended account
        String responseBody = response.getWrittenContent();
        assert responseBody.contains("suspended") : 
            "Response should indicate suspended account";
    }

    /**
     * Property: Valid tokens allow request to proceed.
     * Validates: Requirements 1.2 (positive case)
     */
    @Property(tries = 100)
    void validTokensAllowRequestToProceed(
            @ForAll("protectedEndpoints") String path,
            @ForAll @AlphaChars @StringLength(min = 10, max = 64) String validToken) throws Exception {
        
        // Create a registered eMSP
        RegisteredEmsp registeredEmsp = RegisteredEmsp.builder()
                .id(UUID.randomUUID())
                .countryCode("NL")
                .partyId("TST")
                .tokenC(validToken)
                .versionsUrl("https://example.com/ocpi/versions")
                .status(EmspStatus.REGISTERED)
                .build();
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        stubRepo.addEmspByTokenC(validToken, registeredEmsp);
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", "Token " + validToken);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Filter chain SHOULD be called (request proceeds)
        assert chain.wasCalled() : 
            "Filter chain should be called for valid tokens";
        
        // Response status should NOT be set to 401
        assert response.getStatus() != 401 : 
            "Response should not be 401 for valid tokens";
        
        // Authenticated eMSP should be stored in request
        assert request.getAttribute("authenticatedEmsp") == registeredEmsp : 
            "Authenticated eMSP should be stored in request";
    }

    /**
     * Property: Public endpoints (versions) do not require authentication.
     * Validates: Requirements 1.2 (versions endpoint is public per OCPI spec)
     */
    @Property(tries = 100)
    void publicEndpointsDoNotRequireAuthentication(
            @ForAll("publicEndpoints") String path) throws Exception {
        
        StubEmspRepository stubRepo = new StubEmspRepository();
        StubOnlineTokenRepository stubOnlineTokenRepo = new StubOnlineTokenRepository();
        OcpiAuthFilter filter = new OcpiAuthFilter(stubRepo, stubOnlineTokenRepo);
        
        StubHttpServletRequest request = new StubHttpServletRequest(path, "GET", null);
        StubHttpServletResponse response = new StubHttpServletResponse();
        StubFilterChain chain = new StubFilterChain();
        
        filter.doFilterInternal(request, response, chain);
        
        // Filter chain SHOULD be called (request proceeds without auth)
        assert chain.wasCalled() : 
            "Filter chain should be called for public endpoints";
        
        // Response status should NOT be set to 401
        assert response.getStatus() != 401 : 
            "Response should not be 401 for public endpoints";
    }

    @Provide
    Arbitrary<String> protectedEndpoints() {
        return Arbitraries.of(
                "/ocpi/2.2.1",
                "/ocpi/2.2.1/credentials",
                "/ocpi/2.2.1/cpo/locations",
                "/ocpi/2.2.1/cpo/locations/LOC001",
                "/ocpi/2.2.1/cpo/sessions",
                "/ocpi/2.2.1/cpo/cdrs",
                "/ocpi/2.2.1/cpo/tariffs",
                "/ocpi/2.2.1/cpo/tokens/NL/TST/TOKEN001",
                "/ocpi/2.2.1/cpo/commands/START_SESSION"
        );
    }

    @Provide
    Arbitrary<String> publicEndpoints() {
        return Arbitraries.of(
                "/ocpi/versions",
                "/ocpi/versions/"
        );
    }

    @Provide
    Arbitrary<String> emptyOrBlankStrings() {
        return Arbitraries.of("", "   ", "\t", "\n", "  \t  ");
    }

    @Provide
    Arbitrary<String> malformedAuthHeaders() {
        return Arbitraries.of(
                "Bearer abc123",
                "Basic dXNlcjpwYXNz",
                "token abc123",
                "TOKEN abc123",
                "abc123",
                "Authorization: Token abc123",
                "Tokenxyz"
        );
    }

    // ========== Stub implementations ==========

    /**
     * Stub implementation of OnlineTokenRepository for testing.
     */
    static class StubOnlineTokenRepository implements OnlineTokenRepository {
        private final Map<String, OnlineToken> byToken = new HashMap<>();

        void addToken(String token, OnlineToken onlineToken) {
            byToken.put(token, onlineToken);
        }

        @Override
        public Optional<OnlineToken> findByToken(String token) {
            return Optional.ofNullable(byToken.get(token));
        }

        @Override
        public boolean existsByTokenAndUsedFalse(String token) {
            OnlineToken t = byToken.get(token);
            return t != null && !t.getUsed();
        }

        // JpaRepository methods - not used in tests
        @Override public <S extends OnlineToken> S save(S entity) { return entity; }
        @Override public <S extends OnlineToken> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public Optional<OnlineToken> findById(UUID uuid) { return Optional.empty(); }
        @Override public boolean existsById(UUID uuid) { return false; }
        @Override public List<OnlineToken> findAll() { return List.of(); }
        @Override public List<OnlineToken> findAllById(Iterable<UUID> uuids) { return List.of(); }
        @Override public long count() { return 0; }
        @Override public void deleteById(UUID uuid) {}
        @Override public void delete(OnlineToken entity) {}
        @Override public void deleteAllById(Iterable<? extends UUID> uuids) {}
        @Override public void deleteAll(Iterable<? extends OnlineToken> entities) {}
        @Override public void deleteAll() {}
        @Override public void flush() {}
        @Override public <S extends OnlineToken> S saveAndFlush(S entity) { return entity; }
        @Override public <S extends OnlineToken> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<OnlineToken> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<UUID> uuids) {}
        @Override public void deleteAllInBatch() {}
        @Override public OnlineToken getOne(UUID uuid) { return null; }
        @Override public OnlineToken getById(UUID uuid) { return null; }
        @Override public OnlineToken getReferenceById(UUID uuid) { return null; }
        @Override public <S extends OnlineToken> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends OnlineToken> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends OnlineToken> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends OnlineToken> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
        @Override public <S extends OnlineToken> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends OnlineToken> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends OnlineToken, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<OnlineToken> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<OnlineToken> findAll(org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
    }

    /**
     * Stub implementation of RegisteredEmspRepository for testing.
     */
    static class StubEmspRepository implements RegisteredEmspRepository {
        private final Map<String, RegisteredEmsp> byTokenC = new HashMap<>();
        private final Map<String, RegisteredEmsp> byTokenA = new HashMap<>();

        void addEmspByTokenC(String tokenC, RegisteredEmsp emsp) {
            byTokenC.put(tokenC, emsp);
        }

        void addEmspByTokenA(String tokenA, RegisteredEmsp emsp) {
            byTokenA.put(tokenA, emsp);
        }

        @Override
        public Optional<RegisteredEmsp> findByTokenC(String tokenC) {
            return Optional.ofNullable(byTokenC.get(tokenC));
        }

        @Override
        public Optional<RegisteredEmsp> findByTokenA(String tokenA) {
            return Optional.ofNullable(byTokenA.get(tokenA));
        }

        @Override
        public Optional<RegisteredEmsp> findByCountryCodeAndPartyId(String countryCode, String partyId) {
            return Optional.empty();
        }

        @Override
        public boolean existsByTokenC(String tokenC) {
            return byTokenC.containsKey(tokenC);
        }

        @Override
        public boolean existsByTokenA(String tokenA) {
            return byTokenA.containsKey(tokenA);
        }

        // JpaRepository methods - not used in tests
        @Override public <S extends RegisteredEmsp> S save(S entity) { return entity; }
        @Override public <S extends RegisteredEmsp> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public Optional<RegisteredEmsp> findById(UUID uuid) { return Optional.empty(); }
        @Override public boolean existsById(UUID uuid) { return false; }
        @Override public List<RegisteredEmsp> findAll() { return List.of(); }
        @Override public List<RegisteredEmsp> findAllById(Iterable<UUID> uuids) { return List.of(); }
        @Override public long count() { return 0; }
        @Override public void deleteById(UUID uuid) {}
        @Override public void delete(RegisteredEmsp entity) {}
        @Override public void deleteAllById(Iterable<? extends UUID> uuids) {}
        @Override public void deleteAll(Iterable<? extends RegisteredEmsp> entities) {}
        @Override public void deleteAll() {}
        @Override public void flush() {}
        @Override public <S extends RegisteredEmsp> S saveAndFlush(S entity) { return entity; }
        @Override public <S extends RegisteredEmsp> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<RegisteredEmsp> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<UUID> uuids) {}
        @Override public void deleteAllInBatch() {}
        @Override public RegisteredEmsp getOne(UUID uuid) { return null; }
        @Override public RegisteredEmsp getById(UUID uuid) { return null; }
        @Override public RegisteredEmsp getReferenceById(UUID uuid) { return null; }
        @Override public <S extends RegisteredEmsp> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends RegisteredEmsp> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends RegisteredEmsp> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends RegisteredEmsp> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
        @Override public <S extends RegisteredEmsp> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends RegisteredEmsp> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends RegisteredEmsp, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<RegisteredEmsp> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<RegisteredEmsp> findAll(org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
    }

    /**
     * Stub implementation of HttpServletRequest for testing.
     */
    static class StubHttpServletRequest implements HttpServletRequest {
        private final String requestURI;
        private final String method;
        private final String authHeader;
        private final Map<String, Object> attributes = new HashMap<>();

        StubHttpServletRequest(String requestURI, String method, String authHeader) {
            this.requestURI = requestURI;
            this.method = method;
            this.authHeader = authHeader;
        }

        @Override public String getRequestURI() { return requestURI; }
        @Override public String getMethod() { return method; }
        @Override public String getHeader(String name) {
            if ("Authorization".equalsIgnoreCase(name)) return authHeader;
            return null;
        }
        @Override public void setAttribute(String name, Object o) { attributes.put(name, o); }
        @Override public Object getAttribute(String name) { return attributes.get(name); }

        // Other methods - not used
        @Override public String getAuthType() { return null; }
        @Override public jakarta.servlet.http.Cookie[] getCookies() { return new jakarta.servlet.http.Cookie[0]; }
        @Override public long getDateHeader(String name) { return 0; }
        @Override public Enumeration<String> getHeaders(String name) { return Collections.emptyEnumeration(); }
        @Override public Enumeration<String> getHeaderNames() { return Collections.emptyEnumeration(); }
        @Override public int getIntHeader(String name) { return 0; }
        @Override public String getPathInfo() { return null; }
        @Override public String getPathTranslated() { return null; }
        @Override public String getContextPath() { return ""; }
        @Override public String getQueryString() { return null; }
        @Override public String getRemoteUser() { return null; }
        @Override public boolean isUserInRole(String role) { return false; }
        @Override public java.security.Principal getUserPrincipal() { return null; }
        @Override public String getRequestedSessionId() { return null; }
        @Override public StringBuffer getRequestURL() { return new StringBuffer(requestURI); }
        @Override public String getServletPath() { return ""; }
        @Override public jakarta.servlet.http.HttpSession getSession(boolean create) { return null; }
        @Override public jakarta.servlet.http.HttpSession getSession() { return null; }
        @Override public String changeSessionId() { return null; }
        @Override public boolean isRequestedSessionIdValid() { return false; }
        @Override public boolean isRequestedSessionIdFromCookie() { return false; }
        @Override public boolean isRequestedSessionIdFromURL() { return false; }
        @Override public boolean authenticate(jakarta.servlet.http.HttpServletResponse response) { return false; }
        @Override public void login(String username, String password) {}
        @Override public void logout() {}
        @Override public Collection<jakarta.servlet.http.Part> getParts() { return List.of(); }
        @Override public jakarta.servlet.http.Part getPart(String name) { return null; }
        @Override public <T extends jakarta.servlet.http.HttpUpgradeHandler> T upgrade(Class<T> handlerClass) { return null; }
        @Override public Enumeration<String> getAttributeNames() { return Collections.enumeration(attributes.keySet()); }
        @Override public String getCharacterEncoding() { return "UTF-8"; }
        @Override public void setCharacterEncoding(String env) {}
        @Override public int getContentLength() { return 0; }
        @Override public long getContentLengthLong() { return 0; }
        @Override public String getContentType() { return null; }
        @Override public jakarta.servlet.ServletInputStream getInputStream() { return null; }
        @Override public String getParameter(String name) { return null; }
        @Override public Enumeration<String> getParameterNames() { return Collections.emptyEnumeration(); }
        @Override public String[] getParameterValues(String name) { return new String[0]; }
        @Override public Map<String, String[]> getParameterMap() { return Map.of(); }
        @Override public String getProtocol() { return "HTTP/1.1"; }
        @Override public String getScheme() { return "http"; }
        @Override public String getServerName() { return "localhost"; }
        @Override public int getServerPort() { return 8080; }
        @Override public java.io.BufferedReader getReader() { return null; }
        @Override public String getRemoteAddr() { return "127.0.0.1"; }
        @Override public String getRemoteHost() { return "localhost"; }
        @Override public void removeAttribute(String name) { attributes.remove(name); }
        @Override public java.util.Locale getLocale() { return java.util.Locale.getDefault(); }
        @Override public Enumeration<java.util.Locale> getLocales() { return Collections.enumeration(List.of(java.util.Locale.getDefault())); }
        @Override public boolean isSecure() { return false; }
        @Override public jakarta.servlet.RequestDispatcher getRequestDispatcher(String path) { return null; }
        @Override public int getRemotePort() { return 0; }
        @Override public String getLocalName() { return "localhost"; }
        @Override public String getLocalAddr() { return "127.0.0.1"; }
        @Override public int getLocalPort() { return 8080; }
        @Override public jakarta.servlet.ServletContext getServletContext() { return null; }
        @Override public jakarta.servlet.AsyncContext startAsync() { return null; }
        @Override public jakarta.servlet.AsyncContext startAsync(jakarta.servlet.ServletRequest servletRequest, jakarta.servlet.ServletResponse servletResponse) { return null; }
        @Override public boolean isAsyncStarted() { return false; }
        @Override public boolean isAsyncSupported() { return false; }
        @Override public jakarta.servlet.AsyncContext getAsyncContext() { return null; }
        @Override public jakarta.servlet.DispatcherType getDispatcherType() { return jakarta.servlet.DispatcherType.REQUEST; }
        @Override public String getRequestId() { return ""; }
        @Override public String getProtocolRequestId() { return ""; }
        @Override public jakarta.servlet.ServletConnection getServletConnection() { return null; }
    }

    /**
     * Stub implementation of HttpServletResponse for testing.
     */
    static class StubHttpServletResponse implements HttpServletResponse {
        private int status = 200;
        private String contentType;
        private final StringWriter stringWriter = new StringWriter();
        private final PrintWriter writer = new PrintWriter(stringWriter);

        @Override public void setStatus(int sc) { this.status = sc; }
        @Override public int getStatus() { return status; }
        @Override public void setContentType(String type) { this.contentType = type; }
        @Override public String getContentType() { return contentType; }
        @Override public PrintWriter getWriter() { return writer; }
        
        String getWrittenContent() { return stringWriter.toString(); }

        // Other methods - not used
        @Override public void addCookie(jakarta.servlet.http.Cookie cookie) {}
        @Override public boolean containsHeader(String name) { return false; }
        @Override public String encodeURL(String url) { return url; }
        @Override public String encodeRedirectURL(String url) { return url; }
        @Override public void sendError(int sc, String msg) {}
        @Override public void sendError(int sc) {}
        @Override public void sendRedirect(String location) {}
        @Override public void setDateHeader(String name, long date) {}
        @Override public void addDateHeader(String name, long date) {}
        @Override public void setHeader(String name, String value) {}
        @Override public void addHeader(String name, String value) {}
        @Override public void setIntHeader(String name, int value) {}
        @Override public void addIntHeader(String name, int value) {}
        @Override public String getHeader(String name) { return null; }
        @Override public Collection<String> getHeaders(String name) { return List.of(); }
        @Override public Collection<String> getHeaderNames() { return List.of(); }
        @Override public String getCharacterEncoding() { return "UTF-8"; }
        @Override public jakarta.servlet.ServletOutputStream getOutputStream() { return null; }
        @Override public void setCharacterEncoding(String charset) {}
        @Override public void setContentLength(int len) {}
        @Override public void setContentLengthLong(long len) {}
        @Override public void setBufferSize(int size) {}
        @Override public int getBufferSize() { return 0; }
        @Override public void flushBuffer() {}
        @Override public void resetBuffer() {}
        @Override public boolean isCommitted() { return false; }
        @Override public void reset() {}
        @Override public void setLocale(java.util.Locale loc) {}
        @Override public java.util.Locale getLocale() { return java.util.Locale.getDefault(); }
    }

    /**
     * Stub implementation of FilterChain for testing.
     */
    static class StubFilterChain implements FilterChain {
        private boolean called = false;

        @Override
        public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response) 
                throws IOException, ServletException {
            called = true;
        }

        boolean wasCalled() { return called; }
    }
}

package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.Endpoint;
import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.dto.Version;
import com.ocpi.cpo.dto.VersionDetails;
import com.ocpi.cpo.exception.OcpiClientException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * OCPI Versions Controller.
 * Provides version discovery endpoints for eMSPs.
 * Requirements: 2.1, 2.2, 2.3
 */
@RestController
@RequestMapping("/ocpi")
@Slf4j
public class VersionsController {

    private static final String SUPPORTED_VERSION = "2.2.1";
    private static final String CPO_ROLE = "CPO";

    @Value("${server.port:8080}")
    private int serverPort;

    /**
     * GET /ocpi/versions - Returns list of supported OCPI versions.
     * Requirements: 2.1
     */
    @GetMapping("/versions")
    public ResponseEntity<OcpiResponse<List<Version>>> getVersions(HttpServletRequest request) {
        log.debug("GET /ocpi/versions");
        
        String baseUrl = getBaseUrl(request);
        
        List<Version> versions = List.of(
                Version.builder()
                        .version(SUPPORTED_VERSION)
                        .url(baseUrl + "/ocpi/" + SUPPORTED_VERSION)
                        .build()
        );
        
        return ResponseEntity.ok(OcpiResponse.success(versions));
    }

    /**
     * GET /ocpi/{version} - Returns module endpoints for a specific version.
     * Requirements: 2.2, 2.3
     */
    @GetMapping("/{version}")
    public ResponseEntity<OcpiResponse<VersionDetails>> getVersionDetails(
            @PathVariable String version,
            HttpServletRequest request) {
        
        log.debug("GET /ocpi/{}", version);
        
        // Check if version is supported
        if (!SUPPORTED_VERSION.equals(version)) {
            throw OcpiClientException.notFound("Version " + version + " is not supported");
        }
        
        String baseUrl = getBaseUrl(request);
        String versionUrl = baseUrl + "/ocpi/" + version;
        
        List<Endpoint> endpoints = List.of(
                Endpoint.builder()
                        .identifier("credentials")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/credentials")
                        .build(),
                Endpoint.builder()
                        .identifier("locations")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/locations")
                        .build(),
                Endpoint.builder()
                        .identifier("sessions")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/sessions")
                        .build(),
                Endpoint.builder()
                        .identifier("cdrs")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/cdrs")
                        .build(),
                Endpoint.builder()
                        .identifier("tariffs")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/tariffs")
                        .build(),
                Endpoint.builder()
                        .identifier("tokens")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/tokens")
                        .build(),
                Endpoint.builder()
                        .identifier("commands")
                        .role(CPO_ROLE)
                        .url(versionUrl + "/cpo/commands")
                        .build()
        );
        
        VersionDetails details = VersionDetails.builder()
                .version(version)
                .endpoints(endpoints)
                .build();
        
        return ResponseEntity.ok(OcpiResponse.success(details));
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
        
        // Only include port if it's not the default for the scheme
        if ((scheme.equals("http") && port != 80) || (scheme.equals("https") && port != 443)) {
            url.append(":").append(port);
        }
        
        return url.toString();
    }
}

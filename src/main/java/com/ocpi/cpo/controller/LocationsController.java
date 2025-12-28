package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.Connector;
import com.ocpi.cpo.entity.Evse;
import com.ocpi.cpo.entity.Location;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.service.LocationsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * OCPI Locations Controller.
 * Provides endpoints for retrieving charging locations, EVSEs, and connectors.
 * Requirements: 3.1, 3.2
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/locations")
@RequiredArgsConstructor
@Slf4j
public class LocationsController {

    private static final String X_TOTAL_COUNT = "X-Total-Count";
    private static final String X_LIMIT = "X-Limit";
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final LocationsService locationsService;

    /**
     * GET /ocpi/2.2.1/cpo/locations - Get all locations with pagination.
     * Requirements: 3.1, 3.4, 9.5
     *
     * @param dateFrom Optional filter for locations modified after this timestamp
     * @param offset Pagination offset (default 0)
     * @param limit Pagination limit (default 50, max 100)
     * @return Paginated list of locations
     */
    @GetMapping
    public ResponseEntity<OcpiResponse<List<Location>>> getLocations(
            @RequestParam(value = "date_from", required = false) Instant dateFrom,
            @RequestParam(value = "offset", defaultValue = "0") int offset,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        
        log.debug("GET /ocpi/2.2.1/cpo/locations - dateFrom: {}, offset: {}, limit: {}", 
                dateFrom, offset, limit);
        
        // Validate and constrain limit
        int effectiveLimit = Math.min(Math.max(1, limit), MAX_LIMIT);
        int pageNumber = offset / effectiveLimit;
        
        Pageable pageable = PageRequest.of(pageNumber, effectiveLimit, Sort.by("lastUpdated").descending());
        
        Page<Location> page = locationsService.getLocations(pageable, dateFrom);
        long totalCount = locationsService.getTotalCount(dateFrom);
        
        return ResponseEntity.ok()
                .header(X_TOTAL_COUNT, String.valueOf(totalCount))
                .header(X_LIMIT, String.valueOf(effectiveLimit))
                .body(OcpiResponse.success(page.getContent()));
    }

    /**
     * GET /ocpi/2.2.1/cpo/locations/{location_id} - Get a specific location.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @return The location with all EVSEs and connectors
     */
    @GetMapping("/{location_id}")
    public ResponseEntity<OcpiResponse<Location>> getLocation(
            @PathVariable("location_id") String locationId) {
        
        log.debug("GET /ocpi/2.2.1/cpo/locations/{}", locationId);
        
        Location location = locationsService.getLocation(locationId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Location %s not found", locationId), 2003));
        
        return ResponseEntity.ok(OcpiResponse.success(location));
    }

    /**
     * GET /ocpi/2.2.1/cpo/locations/{location_id}/{evse_uid} - Get a specific EVSE.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @param evseUid The EVSE UID
     * @return The EVSE with all connectors
     */
    @GetMapping("/{location_id}/{evse_uid}")
    public ResponseEntity<OcpiResponse<Evse>> getEvse(
            @PathVariable("location_id") String locationId,
            @PathVariable("evse_uid") String evseUid) {
        
        log.debug("GET /ocpi/2.2.1/cpo/locations/{}/{}", locationId, evseUid);
        
        Evse evse = locationsService.getEvse(locationId, evseUid)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("EVSE %s not found at location %s", evseUid, locationId), 2003));
        
        return ResponseEntity.ok(OcpiResponse.success(evse));
    }

    /**
     * GET /ocpi/2.2.1/cpo/locations/{location_id}/{evse_uid}/{connector_id} - Get a specific connector.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @param evseUid The EVSE UID
     * @param connectorId The connector ID
     * @return The connector
     */
    @GetMapping("/{location_id}/{evse_uid}/{connector_id}")
    public ResponseEntity<OcpiResponse<Connector>> getConnector(
            @PathVariable("location_id") String locationId,
            @PathVariable("evse_uid") String evseUid,
            @PathVariable("connector_id") String connectorId) {
        
        log.debug("GET /ocpi/2.2.1/cpo/locations/{}/{}/{}", locationId, evseUid, connectorId);
        
        Connector connector = locationsService.getConnector(locationId, evseUid, connectorId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Connector %s not found at EVSE %s at location %s", 
                                connectorId, evseUid, locationId), 2003));
        
        return ResponseEntity.ok(OcpiResponse.success(connector));
    }
}

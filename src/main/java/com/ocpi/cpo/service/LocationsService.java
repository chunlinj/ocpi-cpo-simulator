package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.Connector;
import com.ocpi.cpo.entity.Evse;
import com.ocpi.cpo.entity.EvseStatus;
import com.ocpi.cpo.entity.Location;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.ConnectorRepository;
import com.ocpi.cpo.repository.EvseRepository;
import com.ocpi.cpo.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Service for managing OCPI Locations, EVSEs, and Connectors.
 * Requirements: 3.1, 3.2, 3.3
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LocationsService {

    private final LocationRepository locationRepository;
    private final EvseRepository evseRepository;
    private final ConnectorRepository connectorRepository;
    private final PushService pushService;

    /**
     * Get all locations with pagination and optional date filtering.
     * Requirements: 3.1, 3.4
     *
     * @param pageable Pagination parameters
     * @param dateFrom Optional filter for locations modified after this timestamp
     * @return Page of locations
     */
    @Transactional(readOnly = true)
    public Page<Location> getLocations(Pageable pageable, Instant dateFrom) {
        log.debug("Getting locations with pagination: {}, dateFrom: {}", pageable, dateFrom);
        
        if (dateFrom != null) {
            return locationRepository.findByLastUpdatedGreaterThanEqual(dateFrom, pageable);
        }
        return locationRepository.findAll(pageable);
    }

    /**
     * Get total count of locations, optionally filtered by date.
     * Requirements: 3.1, 3.4
     *
     * @param dateFrom Optional filter for locations modified after this timestamp
     * @return Total count of locations
     */
    @Transactional(readOnly = true)
    public long getTotalCount(Instant dateFrom) {
        if (dateFrom != null) {
            return locationRepository.countByLastUpdatedGreaterThanEqual(dateFrom);
        }
        return locationRepository.count();
    }

    /**
     * Get a specific location by ID.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @return Optional containing the location if found
     */
    @Transactional(readOnly = true)
    public Optional<Location> getLocation(String locationId) {
        log.debug("Getting location: {}", locationId);
        return locationRepository.findById(locationId);
    }

    /**
     * Get a specific EVSE within a location.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @param evseUid The EVSE UID
     * @return Optional containing the EVSE if found
     */
    @Transactional(readOnly = true)
    public Optional<Evse> getEvse(String locationId, String evseUid) {
        log.debug("Getting EVSE: {} at location: {}", evseUid, locationId);
        return evseRepository.findByUidAndLocationId(evseUid, locationId);
    }

    /**
     * Get a specific connector within an EVSE.
     * Requirements: 3.2
     *
     * @param locationId The location ID
     * @param evseUid The EVSE UID
     * @param connectorId The connector ID
     * @return Optional containing the connector if found
     */
    @Transactional(readOnly = true)
    public Optional<Connector> getConnector(String locationId, String evseUid, String connectorId) {
        log.debug("Getting connector: {} at EVSE: {} at location: {}", connectorId, evseUid, locationId);
        return connectorRepository.findByIdAndEvseUidAndLocationId(connectorId, evseUid, locationId);
    }

    /**
     * Update the status of an EVSE.
     * Requirements: 3.3
     *
     * @param locationId The location ID
     * @param evseUid The EVSE UID
     * @param status The new status
     * @return The updated EVSE
     * @throws OcpiClientException if EVSE not found
     */
    @Transactional
    public Evse updateEvseStatus(String locationId, String evseUid, EvseStatus status) {
        log.info("Updating EVSE {} status to {} at location {}", evseUid, status, locationId);
        
        Evse evse = evseRepository.findByUidAndLocationId(evseUid, locationId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("EVSE %s not found at location %s", evseUid, locationId), 2003));
        
        evse.setStatus(status);
        evse.setLastUpdated(Instant.now());
        
        // Also update the location's lastUpdated timestamp
        Location location = evse.getLocation();
        if (location != null) {
            location.setLastUpdated(Instant.now());
            locationRepository.save(location);
            
            // Push location update to registered eMSPs (Requirements: 3.3)
            pushService.pushLocation(location);
        }
        
        return evseRepository.save(evse);
    }

    /**
     * Save a location.
     * Requirements: 3.1
     *
     * @param location The location to save
     * @return The saved location
     */
    @Transactional
    public Location saveLocation(Location location) {
        log.info("Saving location: {}", location.getId());
        location.setLastUpdated(Instant.now());
        Location savedLocation = locationRepository.save(location);
        
        // Push location update to registered eMSPs (Requirements: 3.3)
        pushService.pushLocation(savedLocation);
        
        return savedLocation;
    }
}

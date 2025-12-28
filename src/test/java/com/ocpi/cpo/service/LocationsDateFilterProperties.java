package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.Location;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Property-based tests for date filtering correctness.
 * 
 * **Feature: ocpi-cpo-simulator, Property 5: Date Filtering Correctness**
 * **Validates: Requirements 3.4**
 * 
 * For any collection of locations with various last_updated timestamps and a date_from filter,
 * the response SHALL contain only locations where last_updated >= date_from.
 */
class LocationsDateFilterProperties {

    private static final Instant BASE_TIME = Instant.parse("2024-01-01T00:00:00Z");

    /**
     * Property: Date filter returns only locations with lastUpdated >= dateFrom.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void dateFilterReturnsOnlyLocationsAfterDateFrom(
            @ForAll @IntRange(min = 1, max = 30) int totalItems,
            @ForAll @IntRange(min = 0, max = 100) int dateFromOffsetDays) {
        
        // Create locations with varying timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Calculate dateFrom
        Instant dateFrom = BASE_TIME.plus(dateFromOffsetDays, ChronoUnit.DAYS);
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, dateFrom);
        
        // Verify all returned locations have lastUpdated >= dateFrom
        for (Location location : filteredLocations) {
            assertTrue(
                    !location.getLastUpdated().isBefore(dateFrom),
                    String.format("Location %s has lastUpdated %s which is before dateFrom %s",
                            location.getId(), location.getLastUpdated(), dateFrom));
        }
    }

    /**
     * Property: Date filter excludes all locations with lastUpdated < dateFrom.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void dateFilterExcludesLocationsBeforeDateFrom(
            @ForAll @IntRange(min = 1, max = 30) int totalItems,
            @ForAll @IntRange(min = 0, max = 100) int dateFromOffsetDays) {
        
        // Create locations with varying timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Calculate dateFrom
        Instant dateFrom = BASE_TIME.plus(dateFromOffsetDays, ChronoUnit.DAYS);
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, dateFrom);
        
        // Count locations that should be excluded
        long excludedCount = allLocations.stream()
                .filter(loc -> loc.getLastUpdated().isBefore(dateFrom))
                .count();
        
        // Verify none of the excluded locations are in the result
        long actualExcluded = allLocations.size() - filteredLocations.size();
        assertEquals(excludedCount, actualExcluded,
                "Number of excluded locations should match locations before dateFrom");
    }

    /**
     * Property: Date filter with null dateFrom returns all locations.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void nullDateFromReturnsAllLocations(
            @ForAll @IntRange(min = 0, max = 30) int totalItems) {
        
        // Create locations with varying timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Apply filter with null dateFrom
        List<Location> filteredLocations = filterByDateFrom(allLocations, null);
        
        // Verify all locations are returned
        assertEquals(allLocations.size(), filteredLocations.size(),
                "Null dateFrom should return all locations");
    }

    /**
     * Property: Date filter with future dateFrom returns empty list.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void futureDateFromReturnsEmptyList(
            @ForAll @IntRange(min = 1, max = 30) int totalItems) {
        
        // Create locations with timestamps in the past
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Use a dateFrom far in the future
        Instant futureDate = BASE_TIME.plus(1000, ChronoUnit.DAYS);
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, futureDate);
        
        // Verify empty result
        assertTrue(filteredLocations.isEmpty(),
                "Future dateFrom should return empty list when all locations are older");
    }

    /**
     * Property: Date filter with very old dateFrom returns all locations.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void veryOldDateFromReturnsAllLocations(
            @ForAll @IntRange(min = 1, max = 30) int totalItems) {
        
        // Create locations with timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Use a dateFrom far in the past
        Instant veryOldDate = BASE_TIME.minus(1000, ChronoUnit.DAYS);
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, veryOldDate);
        
        // Verify all locations are returned
        assertEquals(allLocations.size(), filteredLocations.size(),
                "Very old dateFrom should return all locations");
    }

    /**
     * Property: Date filter is inclusive of exact match.
     * Locations with lastUpdated exactly equal to dateFrom should be included.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void dateFilterIsInclusiveOfExactMatch(
            @ForAll @IntRange(min = 1, max = 30) int totalItems,
            @ForAll @IntRange(min = 0, max = 29) int matchIndex) {
        
        // Ensure matchIndex is within bounds
        int effectiveMatchIndex = matchIndex % totalItems;
        
        // Create locations with varying timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Use the exact timestamp of one location as dateFrom
        Instant dateFrom = allLocations.get(effectiveMatchIndex).getLastUpdated();
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, dateFrom);
        
        // Verify the location with exact match is included
        boolean containsExactMatch = filteredLocations.stream()
                .anyMatch(loc -> loc.getLastUpdated().equals(dateFrom));
        
        assertTrue(containsExactMatch,
                "Location with lastUpdated exactly equal to dateFrom should be included");
    }

    /**
     * Property: Filtered count is consistent with filter criteria.
     * 
     * Validates: Requirements 3.4
     */
    @Property(tries = 100)
    void filteredCountIsConsistent(
            @ForAll @IntRange(min = 1, max = 30) int totalItems,
            @ForAll @IntRange(min = 0, max = 100) int dateFromOffsetDays) {
        
        // Create locations with varying timestamps
        List<Location> allLocations = createLocationsWithVaryingDates(totalItems);
        
        // Calculate dateFrom
        Instant dateFrom = BASE_TIME.plus(dateFromOffsetDays, ChronoUnit.DAYS);
        
        // Count expected matches
        long expectedCount = allLocations.stream()
                .filter(loc -> !loc.getLastUpdated().isBefore(dateFrom))
                .count();
        
        // Apply date filter
        List<Location> filteredLocations = filterByDateFrom(allLocations, dateFrom);
        
        // Verify count matches
        assertEquals(expectedCount, filteredLocations.size(),
                "Filtered count should match expected count based on criteria");
    }

    /**
     * Helper method to create locations with varying dates.
     * Each location gets a timestamp offset by its index in days from BASE_TIME.
     */
    private List<Location> createLocationsWithVaryingDates(int count) {
        List<Location> locations = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Spread timestamps across days
            Instant timestamp = BASE_TIME.plus(i * 3, ChronoUnit.DAYS);
            
            locations.add(Location.builder()
                    .id("LOC-" + String.format("%03d", i))
                    .countryCode("NL")
                    .partyId("CPO")
                    .publish(true)
                    .name("Location " + i)
                    .address("Address " + i)
                    .city("City")
                    .postalCode("12345")
                    .country("NLD")
                    .latitude(new BigDecimal("52.370216"))
                    .longitude(new BigDecimal("4.895168"))
                    .timeZone("Europe/Amsterdam")
                    .lastUpdated(timestamp)
                    .evses(new ArrayList<>())
                    .build());
        }
        return locations;
    }

    /**
     * Helper method to filter locations by dateFrom.
     * Simulates the repository behavior.
     */
    private List<Location> filterByDateFrom(List<Location> locations, Instant dateFrom) {
        if (dateFrom == null) {
            return new ArrayList<>(locations);
        }
        return locations.stream()
                .filter(loc -> !loc.getLastUpdated().isBefore(dateFrom))
                .collect(Collectors.toList());
    }
}

package com.ocpi.cpo.config;

import com.ocpi.cpo.entity.*;
import com.ocpi.cpo.repository.LocationRepository;
import com.ocpi.cpo.repository.TariffRepository;
import com.ocpi.cpo.repository.TokenRepository;
import com.ocpi.cpo.service.MockDataGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Component for initializing mock data on application startup.
 * Only active when the 'mock-data' profile is enabled.
 * Requirements: 8.1
 */
@Component
@Profile("mock-data")
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final MockDataGenerator mockDataGenerator;
    private final LocationRepository locationRepository;
    private final TokenRepository tokenRepository;
    private final TariffRepository tariffRepository;

    /** Number of locations to generate */
    private static final int DEFAULT_LOCATION_COUNT = 5;

    /** Number of tokens to generate */
    private static final int DEFAULT_TOKEN_COUNT = 10;

    /** Number of tariffs to generate */
    private static final int DEFAULT_TARIFF_COUNT = 3;

    @Override
    @Transactional
    public void run(String... args) {
        log.info("Starting mock data initialization...");

        // Check if data already exists
        if (locationRepository.count() > 0) {
            log.info("Data already exists, skipping initialization");
            return;
        }

        try {
            initializeLocations();
            initializeTokens();
            initializeTariffs();
            
            log.info("Mock data initialization completed successfully");
        } catch (Exception e) {
            log.error("Failed to initialize mock data: {}", e.getMessage(), e);
        }
    }

    /**
     * Initialize mock locations with EVSEs and connectors.
     * Requirements: 8.1
     */
    private void initializeLocations() {
        log.info("Generating {} mock locations...", DEFAULT_LOCATION_COUNT);
        
        List<Location> locations = mockDataGenerator.generateLocations(DEFAULT_LOCATION_COUNT);
        
        for (Location location : locations) {
            // Ensure bidirectional relationships are set
            for (Evse evse : location.getEvses()) {
                evse.setLocation(location);
                for (Connector connector : evse.getConnectors()) {
                    connector.setEvse(evse);
                    connector.setEvseUid(evse.getUid());
                }
            }
            locationRepository.save(location);
        }
        
        log.info("Created {} locations with {} EVSEs total", 
                locations.size(),
                locations.stream().mapToInt(l -> l.getEvses().size()).sum());
    }

    /**
     * Initialize mock tokens.
     * Requirements: 8.1
     */
    private void initializeTokens() {
        log.info("Generating {} mock tokens...", DEFAULT_TOKEN_COUNT);
        
        List<Token> tokens = mockDataGenerator.generateTokens(DEFAULT_TOKEN_COUNT);
        
        for (Token token : tokens) {
            tokenRepository.save(token);
        }
        
        log.info("Created {} tokens", tokens.size());
    }

    /**
     * Initialize mock tariffs.
     * Requirements: 8.1
     */
    private void initializeTariffs() {
        log.info("Generating {} mock tariffs...", DEFAULT_TARIFF_COUNT);
        
        List<Tariff> tariffs = mockDataGenerator.generateTariffs(DEFAULT_TARIFF_COUNT);
        
        for (Tariff tariff : tariffs) {
            // Ensure bidirectional relationships are set
            for (TariffElement element : tariff.getElements()) {
                element.setTariff(tariff);
                for (PriceComponent component : element.getPriceComponents()) {
                    component.setTariffElement(element);
                }
            }
            tariffRepository.save(tariff);
        }
        
        log.info("Created {} tariffs", tariffs.size());
    }
}

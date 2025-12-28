package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Service for generating mock OCPI data.
 * Used for testing and simulation purposes.
 * Requirements: 8.1
 */
@Service
@Slf4j
public class MockDataGenerator {

    private final Random random = new Random();

    // Sample data for realistic mock generation
    private static final String[] CITY_NAMES = {
            "Beijing", "Shanghai", "Shenzhen", "Guangzhou", "Hangzhou",
            "Nanjing", "Chengdu", "Wuhan", "Xi'an", "Suzhou"
    };

    private static final String[] STREET_NAMES = {
            "Zhongshan Road", "Jiefang Avenue", "Renmin Street", "Nanjing Road",
            "Chang'an Avenue", "Huaihai Road", "Tianhe Road", "Binjiang Avenue"
    };

    private static final String[] LOCATION_NAMES = {
            "City Center Charging Station", "Mall Parking Charging Hub",
            "Highway Service Area", "Office Building Charging Point",
            "Residential Complex Station", "Airport Charging Center",
            "Train Station Charging Hub", "Shopping Plaza Station"
    };

    private static final String[] ISSUER_NAMES = {
            "State Grid EV", "China Southern Power", "TELD", "Star Charge",
            "NIO Power", "XPeng Charging", "BYD Energy", "Aion Charge"
    };

    private static final String DEFAULT_COUNTRY_CODE = "CN";
    private static final String DEFAULT_PARTY_ID = "CPO";
    private static final String DEFAULT_CURRENCY = "CNY";
    private static final String DEFAULT_TIMEZONE = "Asia/Shanghai";

    /**
     * Generate a list of mock locations with EVSEs and connectors.
     * Requirements: 8.1
     *
     * @param count Number of locations to generate
     * @return List of generated locations
     */
    public List<Location> generateLocations(int count) {
        log.info("Generating {} mock locations", count);
        List<Location> locations = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            Location location = generateLocation(i);
            locations.add(location);
        }

        return locations;
    }

    /**
     * Generate a single mock location with EVSEs and connectors.
     *
     * @param index Index for unique ID generation
     * @return Generated location
     */
    private Location generateLocation(int index) {
        String locationId = String.format("LOC-%03d", index + 1);
        String city = CITY_NAMES[random.nextInt(CITY_NAMES.length)];
        String street = STREET_NAMES[random.nextInt(STREET_NAMES.length)];
        String name = LOCATION_NAMES[random.nextInt(LOCATION_NAMES.length)];

        Location location = Location.builder()
                .id(locationId)
                .countryCode(DEFAULT_COUNTRY_CODE)
                .partyId(DEFAULT_PARTY_ID)
                .publish(true)
                .name(name + " #" + (index + 1))
                .address(street + " No." + (random.nextInt(200) + 1))
                .city(city)
                .postalCode(String.format("%06d", random.nextInt(999999)))
                .country(DEFAULT_COUNTRY_CODE)
                .latitude(BigDecimal.valueOf(30.0 + random.nextDouble() * 10))
                .longitude(BigDecimal.valueOf(110.0 + random.nextDouble() * 20))
                .timeZone(DEFAULT_TIMEZONE)
                .lastUpdated(Instant.now())
                .evses(new ArrayList<>())
                .build();

        // Generate 2-4 EVSEs per location
        int evseCount = random.nextInt(3) + 2;
        List<Evse> evses = generateEvses(location, evseCount);
        location.setEvses(evses);

        return location;
    }

    /**
     * Generate EVSEs for a location.
     * Requirements: 8.1
     *
     * @param location The parent location
     * @param count Number of EVSEs to generate
     * @return List of generated EVSEs
     */
    public List<Evse> generateEvses(Location location, int count) {
        log.debug("Generating {} EVSEs for location {}", count, location.getId());
        List<Evse> evses = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            Evse evse = generateEvse(location, i);
            evses.add(evse);
        }

        return evses;
    }

    /**
     * Generate a single EVSE with connectors.
     *
     * @param location The parent location
     * @param index Index for unique ID generation
     * @return Generated EVSE
     */
    private Evse generateEvse(Location location, int index) {
        String evseUid = String.format("%s-EVSE-%02d", location.getId(), index + 1);
        String evseId = String.format("%s*E%02d", DEFAULT_PARTY_ID, index + 1);

        // Most EVSEs should be AVAILABLE, some CHARGING or other statuses
        EvseStatus status = generateRandomEvseStatus();

        Evse evse = Evse.builder()
                .uid(evseUid)
                .location(location)
                .evseId(evseId)
                .status(status)
                .lastUpdated(Instant.now())
                .connectors(new ArrayList<>())
                .build();

        // Generate 1-2 connectors per EVSE
        int connectorCount = random.nextInt(2) + 1;
        List<Connector> connectors = generateConnectors(evse, connectorCount);
        evse.setConnectors(connectors);

        return evse;
    }

    /**
     * Generate connectors for an EVSE.
     * Requirements: 8.1
     *
     * @param evse The parent EVSE
     * @param count Number of connectors to generate
     * @return List of generated connectors
     */
    public List<Connector> generateConnectors(Evse evse, int count) {
        log.debug("Generating {} connectors for EVSE {}", count, evse.getUid());
        List<Connector> connectors = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            Connector connector = generateConnector(evse, i);
            connectors.add(connector);
        }

        return connectors;
    }

    /**
     * Generate a single connector.
     *
     * @param evse The parent EVSE
     * @param index Index for unique ID generation
     * @return Generated connector
     */
    private Connector generateConnector(Evse evse, int index) {
        String connectorId = String.valueOf(index + 1);

        // Common connector types in China
        ConnectorStandard[] commonStandards = {
                ConnectorStandard.GBT_AC,
                ConnectorStandard.GBT_DC,
                ConnectorStandard.IEC_62196_T2,
                ConnectorStandard.IEC_62196_T2_COMBO
        };
        ConnectorStandard standard = commonStandards[random.nextInt(commonStandards.length)];

        // Determine power type based on standard
        PowerType powerType;
        int maxVoltage;
        int maxAmperage;
        int maxPower;

        if (standard == ConnectorStandard.GBT_DC || standard == ConnectorStandard.IEC_62196_T2_COMBO) {
            powerType = PowerType.DC;
            maxVoltage = 750;
            maxAmperage = random.nextBoolean() ? 200 : 125;
            maxPower = maxVoltage * maxAmperage / 1000;
        } else {
            powerType = random.nextBoolean() ? PowerType.AC_3_PHASE : PowerType.AC_1_PHASE;
            maxVoltage = powerType == PowerType.AC_3_PHASE ? 400 : 230;
            maxAmperage = powerType == PowerType.AC_3_PHASE ? 32 : 16;
            maxPower = powerType == PowerType.AC_3_PHASE ? 22 : 7;
        }

        return Connector.builder()
                .id(connectorId)
                .evseUid(evse.getUid())
                .evse(evse)
                .standard(standard)
                .format(random.nextBoolean() ? ConnectorFormat.CABLE : ConnectorFormat.SOCKET)
                .powerType(powerType)
                .maxVoltage(maxVoltage)
                .maxAmperage(maxAmperage)
                .maxElectricPower(maxPower * 1000)
                .lastUpdated(Instant.now())
                .build();
    }

    /**
     * Generate a random EVSE status with realistic distribution.
     * Most EVSEs should be AVAILABLE.
     *
     * @return Random EVSE status
     */
    private EvseStatus generateRandomEvseStatus() {
        int rand = random.nextInt(100);
        if (rand < 70) {
            return EvseStatus.AVAILABLE;
        } else if (rand < 85) {
            return EvseStatus.CHARGING;
        } else if (rand < 92) {
            return EvseStatus.RESERVED;
        } else if (rand < 97) {
            return EvseStatus.OUTOFORDER;
        } else {
            return EvseStatus.INOPERATIVE;
        }
    }

    /**
     * Generate a mock token.
     * Requirements: 8.1
     *
     * @return Generated token
     */
    public Token generateToken() {
        String uid = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String contractId = "CONTRACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String issuer = ISSUER_NAMES[random.nextInt(ISSUER_NAMES.length)];

        TokenType[] tokenTypes = {TokenType.RFID, TokenType.APP_USER, TokenType.AD_HOC_USER};
        TokenType type = tokenTypes[random.nextInt(tokenTypes.length)];

        return Token.builder()
                .countryCode(DEFAULT_COUNTRY_CODE)
                .partyId("EMP")
                .uid(uid)
                .type(type)
                .contractId(contractId)
                .issuer(issuer)
                .valid(random.nextInt(100) < 95) // 95% valid tokens
                .whitelist(WhitelistType.ALLOWED)
                .lastUpdated(Instant.now())
                .build();
    }

    /**
     * Generate multiple mock tokens.
     * Requirements: 8.1
     *
     * @param count Number of tokens to generate
     * @return List of generated tokens
     */
    public List<Token> generateTokens(int count) {
        log.info("Generating {} mock tokens", count);
        List<Token> tokens = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            tokens.add(generateToken());
        }

        return tokens;
    }

    /**
     * Generate a mock tariff.
     * Requirements: 8.1
     *
     * @return Generated tariff
     */
    public Tariff generateTariff() {
        String tariffId = "TARIFF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        TariffType[] tariffTypes = {TariffType.REGULAR, TariffType.AD_HOC_PAYMENT};
        TariffType type = tariffTypes[random.nextInt(tariffTypes.length)];

        Tariff tariff = Tariff.builder()
                .id(tariffId)
                .countryCode(DEFAULT_COUNTRY_CODE)
                .partyId(DEFAULT_PARTY_ID)
                .currency(DEFAULT_CURRENCY)
                .type(type)
                .lastUpdated(Instant.now())
                .elements(new ArrayList<>())
                .build();

        // Add tariff elements with price components
        TariffElement element = TariffElement.builder()
                .priceComponents(new ArrayList<>())
                .build();

        // Energy price component (per kWh)
        PriceComponent energyComponent = PriceComponent.builder()
                .type(TariffDimensionType.ENERGY)
                .price(BigDecimal.valueOf(0.8 + random.nextDouble() * 0.6)) // 0.8-1.4 CNY/kWh
                .vat(BigDecimal.valueOf(13.0))
                .stepSize(1000) // 1 Wh step
                .build();
        element.addPriceComponent(energyComponent);

        // Optionally add time-based component
        if (random.nextBoolean()) {
            PriceComponent timeComponent = PriceComponent.builder()
                    .type(TariffDimensionType.TIME)
                    .price(BigDecimal.valueOf(0.1 + random.nextDouble() * 0.2)) // 0.1-0.3 CNY/hour
                    .vat(BigDecimal.valueOf(13.0))
                    .stepSize(60) // 1 minute step
                    .build();
            element.addPriceComponent(timeComponent);
        }

        // Optionally add parking fee
        if (random.nextBoolean()) {
            PriceComponent parkingComponent = PriceComponent.builder()
                    .type(TariffDimensionType.PARKING_TIME)
                    .price(BigDecimal.valueOf(2.0 + random.nextDouble() * 3.0)) // 2-5 CNY/hour
                    .vat(BigDecimal.valueOf(13.0))
                    .stepSize(900) // 15 minute step
                    .build();
            element.addPriceComponent(parkingComponent);
        }

        tariff.addElement(element);

        return tariff;
    }

    /**
     * Generate multiple mock tariffs.
     * Requirements: 8.1
     *
     * @param count Number of tariffs to generate
     * @return List of generated tariffs
     */
    public List<Tariff> generateTariffs(int count) {
        log.info("Generating {} mock tariffs", count);
        List<Tariff> tariffs = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            tariffs.add(generateTariff());
        }

        return tariffs;
    }

    /**
     * Get a random valid EVSE status for status transitions.
     * Requirements: 8.3
     *
     * @return A valid EVSE status
     */
    public EvseStatus getRandomValidEvseStatus() {
        EvseStatus[] validStatuses = EvseStatus.values();
        return validStatuses[random.nextInt(validStatuses.length)];
    }
}

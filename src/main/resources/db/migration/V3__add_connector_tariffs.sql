-- V3: Add connector_tariffs table for OCPI 2.2.1 tariff_ids support
-- Per OCPI spec, connectors reference tariffs via tariff_ids array

CREATE TABLE connector_tariffs (
    connector_id VARCHAR(36) NOT NULL,
    evse_uid VARCHAR(36) NOT NULL,
    tariff_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (connector_id, evse_uid, tariff_id),
    FOREIGN KEY (connector_id, evse_uid) REFERENCES connectors(id, evse_uid) ON DELETE CASCADE
);

CREATE INDEX idx_connector_tariffs_tariff ON connector_tariffs(tariff_id);

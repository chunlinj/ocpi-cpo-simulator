-- OCPI CPO Simulator Database Schema
-- Version: 1.0
-- Requirements: 1.1, 3.1, 4.1, 5.1, 7.1

-- CPO自身配置 (本系统的身份信息)
CREATE TABLE cpo_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    party_id VARCHAR(3) NOT NULL,
    country_code VARCHAR(2) NOT NULL,
    business_name VARCHAR(100) NOT NULL,
    website VARCHAR(255),
    logo_url VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 已注册的eMSP凭证 (存储eMSP的信息和token)
CREATE TABLE registered_emsp (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- eMSP身份信息
    party_id VARCHAR(3) NOT NULL,
    country_code VARCHAR(2) NOT NULL,
    business_name VARCHAR(100),
    -- Token管理
    token_a VARCHAR(255),                    -- 初始token (注册前使用)
    token_c VARCHAR(255) UNIQUE,             -- CPO生成的token，eMSP用来调用CPO API
    emsp_token VARCHAR(255),                 -- eMSP提供的token，CPO用来调用eMSP API (推送用)
    -- eMSP的版本端点
    versions_url VARCHAR(500) NOT NULL,
    -- 状态
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, REGISTERED, SUSPENDED
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE(country_code, party_id)
);

-- eMSP的模块端点 (CPO推送数据时使用)
CREATE TABLE emsp_endpoints (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    emsp_id UUID REFERENCES registered_emsp(id) ON DELETE CASCADE,
    module_id VARCHAR(50) NOT NULL,          -- locations, sessions, cdrs, commands等
    url VARCHAR(500) NOT NULL,
    UNIQUE(emsp_id, module_id)
);

-- 充电站点
CREATE TABLE locations (
    id VARCHAR(36) PRIMARY KEY,
    country_code VARCHAR(2) NOT NULL,
    party_id VARCHAR(3) NOT NULL,
    publish BOOLEAN NOT NULL DEFAULT true,
    name VARCHAR(255),
    address VARCHAR(255) NOT NULL,
    city VARCHAR(100) NOT NULL,
    postal_code VARCHAR(20),
    country VARCHAR(3) NOT NULL,
    latitude DECIMAL(9,6) NOT NULL,
    longitude DECIMAL(9,6) NOT NULL,
    time_zone VARCHAR(50) NOT NULL,
    last_updated TIMESTAMP NOT NULL
);


-- 充电桩 (EVSE)
CREATE TABLE evses (
    uid VARCHAR(36) PRIMARY KEY,
    location_id VARCHAR(36) REFERENCES locations(id) ON DELETE CASCADE,
    evse_id VARCHAR(48),
    status VARCHAR(20) NOT NULL,
    last_updated TIMESTAMP NOT NULL
);

-- 连接器
CREATE TABLE connectors (
    id VARCHAR(36) NOT NULL,
    evse_uid VARCHAR(36) REFERENCES evses(uid) ON DELETE CASCADE,
    standard VARCHAR(20) NOT NULL,
    format VARCHAR(10) NOT NULL,
    power_type VARCHAR(10) NOT NULL,
    max_voltage INTEGER NOT NULL,
    max_amperage INTEGER NOT NULL,
    max_electric_power INTEGER,
    last_updated TIMESTAMP NOT NULL,
    PRIMARY KEY (evse_uid, id)
);

-- 用户Token
CREATE TABLE tokens (
    uid VARCHAR(36) NOT NULL,
    country_code VARCHAR(2) NOT NULL,
    party_id VARCHAR(3) NOT NULL,
    type VARCHAR(20) NOT NULL,
    contract_id VARCHAR(36) NOT NULL,
    issuer VARCHAR(64) NOT NULL,
    valid BOOLEAN NOT NULL,
    whitelist VARCHAR(20) NOT NULL,
    last_updated TIMESTAMP NOT NULL,
    PRIMARY KEY (country_code, party_id, uid)
);

-- 充电会话
CREATE TABLE sessions (
    id VARCHAR(36) PRIMARY KEY,
    country_code VARCHAR(2) NOT NULL,
    party_id VARCHAR(3) NOT NULL,
    start_date_time TIMESTAMP NOT NULL,
    end_date_time TIMESTAMP,
    kwh DECIMAL(10,4) NOT NULL DEFAULT 0,
    token_uid VARCHAR(36) NOT NULL,
    token_type VARCHAR(20) NOT NULL,
    auth_method VARCHAR(20) NOT NULL,
    authorization_reference VARCHAR(36),     -- eMSP提供的授权引用
    location_id VARCHAR(36) NOT NULL,
    evse_uid VARCHAR(36) NOT NULL,
    connector_id VARCHAR(36) NOT NULL,
    meter_id VARCHAR(255),                   -- 电表ID
    currency VARCHAR(3) NOT NULL,
    total_cost DECIMAL(10,4),
    status VARCHAR(20) NOT NULL,
    last_updated TIMESTAMP NOT NULL
);

-- 充电详单 (CDR)
CREATE TABLE cdrs (
    id VARCHAR(39) PRIMARY KEY,              -- 允许更长ID用于Credit CDR
    country_code VARCHAR(2) NOT NULL,
    party_id VARCHAR(3) NOT NULL,
    start_date_time TIMESTAMP NOT NULL,
    end_date_time TIMESTAMP NOT NULL,
    session_id VARCHAR(36),
    token_uid VARCHAR(36) NOT NULL,
    token_type VARCHAR(20) NOT NULL,
    auth_method VARCHAR(20) NOT NULL,
    authorization_reference VARCHAR(36),     -- eMSP提供的授权引用
    location_id VARCHAR(36) NOT NULL,
    evse_uid VARCHAR(36) NOT NULL,
    connector_id VARCHAR(36) NOT NULL,
    meter_id VARCHAR(255),
    currency VARCHAR(3) NOT NULL,
    total_cost DECIMAL(10,4) NOT NULL,
    total_fixed_cost DECIMAL(10,4),
    total_energy DECIMAL(10,4) NOT NULL,
    total_energy_cost DECIMAL(10,4),
    total_time DECIMAL(10,4) NOT NULL,       -- 总时长(小时)
    total_time_cost DECIMAL(10,4),
    total_parking_time DECIMAL(10,4),        -- 停车时长(小时)
    total_parking_cost DECIMAL(10,4),
    total_reservation_cost DECIMAL(10,4),
    credit BOOLEAN DEFAULT FALSE,            -- 是否为Credit CDR
    credit_reference_id VARCHAR(39),         -- 原CDR ID (Credit CDR时使用)
    remark VARCHAR(255),
    last_updated TIMESTAMP NOT NULL
);

-- 电价/费率表
CREATE TABLE tariffs (
    id VARCHAR(36) PRIMARY KEY,
    country_code VARCHAR(2) NOT NULL,
    party_id VARCHAR(3) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    type VARCHAR(20),                        -- REGULAR, AD_HOC_PAYMENT等
    tariff_alt_url VARCHAR(500),
    min_price DECIMAL(10,4),
    max_price DECIMAL(10,4),
    start_date_time TIMESTAMP,
    end_date_time TIMESTAMP,
    last_updated TIMESTAMP NOT NULL,
    UNIQUE(country_code, party_id, id)
);

-- 费率元素 (一个Tariff可以有多个TariffElement)
CREATE TABLE tariff_elements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tariff_id VARCHAR(36) REFERENCES tariffs(id) ON DELETE CASCADE,
    element_order INTEGER NOT NULL           -- 元素顺序
);

-- 价格组件 (一个TariffElement可以有多个PriceComponent)
CREATE TABLE price_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tariff_element_id UUID REFERENCES tariff_elements(id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL,               -- ENERGY, FLAT, PARKING_TIME, TIME
    price DECIMAL(10,4) NOT NULL,
    vat DECIMAL(5,2),
    step_size INTEGER NOT NULL DEFAULT 1
);

-- 预约
CREATE TABLE reservations (
    id VARCHAR(36) PRIMARY KEY,
    evse_uid VARCHAR(36) REFERENCES evses(uid) ON DELETE CASCADE,
    token_uid VARCHAR(36) NOT NULL,
    expiry_date TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 创建索引以提高查询性能
CREATE INDEX idx_locations_last_updated ON locations(last_updated);
CREATE INDEX idx_evses_location_id ON evses(location_id);
CREATE INDEX idx_evses_status ON evses(status);
CREATE INDEX idx_connectors_evse_uid ON connectors(evse_uid);
CREATE INDEX idx_sessions_last_updated ON sessions(last_updated);
CREATE INDEX idx_sessions_status ON sessions(status);
CREATE INDEX idx_cdrs_last_updated ON cdrs(last_updated);
CREATE INDEX idx_tariffs_last_updated ON tariffs(last_updated);
CREATE INDEX idx_reservations_evse_uid ON reservations(evse_uid);
CREATE INDEX idx_reservations_expiry_date ON reservations(expiry_date);

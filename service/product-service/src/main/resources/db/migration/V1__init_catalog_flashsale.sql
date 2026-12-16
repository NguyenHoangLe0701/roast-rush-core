CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    slug VARCHAR(160) NOT NULL UNIQUE,
    origin_country VARCHAR(100) NOT NULL,
    region VARCHAR(120) NOT NULL,
    varietal VARCHAR(120) NOT NULL,
    altitude_masl VARCHAR(60) NOT NULL,
    cupping_score DOUBLE NOT NULL,
    roast_level VARCHAR(30) NOT NULL,
    process_method VARCHAR(40) NOT NULL,
    sku_code VARCHAR(80) NOT NULL UNIQUE,
    weight_grams INT NOT NULL DEFAULT 250,
    base_price_vnd BIGINT NOT NULL,
    available_stock INT NOT NULL,
    short_description VARCHAR(500),
    thumbnail_url VARCHAR(500),
    tasting_notes_csv VARCHAR(300),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS flash_sale_items (
    id VARCHAR(64) PRIMARY KEY,
    campaign_id VARCHAR(64) NOT NULL,
    product_id VARCHAR(64) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    sku_code VARCHAR(80) NOT NULL,
    original_price_vnd BIGINT NOT NULL,
    sale_price_vnd BIGINT NOT NULL,
    total_allocated_stock INT NOT NULL,
    remaining_stock INT NOT NULL,
    sold_quantity INT NOT NULL DEFAULT 0,
    max_per_customer INT NOT NULL DEFAULT 2,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS vouchers (
    code VARCHAR(40) PRIMARY KEY,
    description VARCHAR(255) NOT NULL,
    discount_type VARCHAR(20) NOT NULL,
    discount_value BIGINT NOT NULL,
    min_order_vnd BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);


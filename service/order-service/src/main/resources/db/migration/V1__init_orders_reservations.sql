CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(64) PRIMARY KEY,
    order_code VARCHAR(40) NOT NULL UNIQUE,
    user_id VARCHAR(64) NOT NULL,
    recipient_name VARCHAR(150) NOT NULL,
    recipient_phone VARCHAR(30) NOT NULL,
    street_address VARCHAR(300) NOT NULL,
    subtotal_amount_vnd BIGINT NOT NULL DEFAULT 0,
    shipping_fee_vnd BIGINT NOT NULL DEFAULT 0,
    discount_amount_vnd BIGINT NOT NULL DEFAULT 0,
    total_payable_vnd BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT',
    paid_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS order_items (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64) NOT NULL,
    sku_id VARCHAR(64) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    sku_code VARCHAR(80) NOT NULL,
    weight_grams INT NOT NULL DEFAULT 250,
    grind_option VARCHAR(40) NOT NULL DEFAULT 'WHOLE_BEAN',
    quantity INT NOT NULL,
    unit_price_vnd BIGINT NOT NULL,
    subtotal_vnd BIGINT NOT NULL,
    flash_sale_item_id VARCHAR(64) NULL
);

CREATE TABLE IF NOT EXISTS stock_reservations (
    id VARCHAR(64) PRIMARY KEY,
    reservation_token VARCHAR(80) NOT NULL UNIQUE,
    order_code VARCHAR(40) NOT NULL,
    sku_id VARCHAR(64) NOT NULL,
    flash_sale_item_id VARCHAR(64) NULL,
    user_id VARCHAR(64) NOT NULL,
    quantity INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'HOLDING',
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);


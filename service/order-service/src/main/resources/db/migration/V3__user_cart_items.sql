CREATE TABLE IF NOT EXISTS user_cart_items (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    sku_id VARCHAR(64) NOT NULL,
    product_id VARCHAR(64) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    sku_code VARCHAR(80) NOT NULL,
    thumbnail_url VARCHAR(500),
    weight_grams INT NOT NULL DEFAULT 250,
    grind_option VARCHAR(40) NOT NULL DEFAULT 'WHOLE_BEAN',
    quantity INT NOT NULL,
    unit_price_vnd BIGINT NOT NULL,
    is_flash_sale_applied BOOLEAN NOT NULL DEFAULT FALSE,
    flash_sale_item_id VARCHAR(64),
    max_allowed_quantity INT NOT NULL DEFAULT 10,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_user_cart_items_user ON user_cart_items(user_id);


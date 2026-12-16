CREATE TABLE IF NOT EXISTS payment_transactions (
    id VARCHAR(64) PRIMARY KEY,
    order_code VARCHAR(40) NOT NULL,
    transaction_ref VARCHAR(100) NOT NULL UNIQUE,
    provider_transaction_no VARCHAR(100) NULL,
    provider VARCHAR(20) NOT NULL,
    amount_vnd BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    processed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS system_settings (
    id VARCHAR(32) PRIMARY KEY,
    reservation_ttl_minutes INT NOT NULL DEFAULT 15,
    free_shipping_threshold_vnd BIGINT NOT NULL DEFAULT 500000,
    vnpay_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    vnpay_verify_hmac BOOLEAN NOT NULL DEFAULT TRUE,
    momo_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    momo_verify_hmac BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);


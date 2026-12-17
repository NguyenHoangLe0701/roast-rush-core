CREATE INDEX idx_pay_tx_order_created ON payment_transactions (order_code, created_at);
CREATE INDEX idx_outbox_status_retry ON settlement_outbox (status, next_retry_at);


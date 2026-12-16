CREATE INDEX IF NOT EXISTS idx_products_active_updated ON products (active, updated_at);
CREATE INDEX IF NOT EXISTS idx_reviews_product_created ON product_reviews (product_id, created_at);


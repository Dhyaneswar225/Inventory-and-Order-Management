-- Execute with psql against the PostgreSQL maintenance database (usually postgres).

SELECT 'CREATE DATABASE storedb'
WHERE NOT EXISTS (
    SELECT FROM pg_database WHERE datname = 'storedb'
)\gexec

\connect storedb

-- Products table
CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    sku VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    price NUMERIC(12,2) NOT NULL CHECK (price > 0),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Customer orders table
CREATE TABLE IF NOT EXISTS customer_orders (
    id BIGSERIAL PRIMARY KEY,
    customer_email VARCHAR(254) NOT NULL,
    total NUMERIC(14,2) NOT NULL CHECK (total >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'PLACED'
        CHECK (status IN ('PLACED', 'CANCELLED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Ensure compatibility with an existing customer_orders table
ALTER TABLE customer_orders
    ADD COLUMN IF NOT EXISTS status VARCHAR(20) DEFAULT 'PLACED';

UPDATE customer_orders
SET status = 'PLACED'
WHERE status IS NULL;

ALTER TABLE customer_orders
    ALTER COLUMN status SET DEFAULT 'PLACED';

ALTER TABLE customer_orders
    ALTER COLUMN status SET NOT NULL;

-- Order items table
CREATE TABLE IF NOT EXISTS order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL
        REFERENCES customer_orders(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    sku VARCHAR(64) NOT NULL,
    product_name VARCHAR(160) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12,2) NOT NULL CHECK (unit_price > 0),
    line_total NUMERIC(14,2) NOT NULL CHECK (line_total > 0)
);

-- Inventory adjustment audit table
CREATE TABLE IF NOT EXISTS inventory_adjustments (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    sku VARCHAR(64) NOT NULL,
    quantity_delta INTEGER NOT NULL CHECK (quantity_delta <> 0),
    quantity_before INTEGER NOT NULL CHECK (quantity_before >= 0),
    quantity_after INTEGER NOT NULL CHECK (quantity_after >= 0),
    reason VARCHAR(250) NOT NULL,
    order_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_order_items_order_id
    ON order_items(order_id);

CREATE INDEX IF NOT EXISTS idx_products_name
    ON products(name);

CREATE INDEX IF NOT EXISTS idx_inventory_adjustments_product_id
    ON inventory_adjustments(product_id);

CREATE INDEX IF NOT EXISTS idx_inventory_adjustments_order_id
    ON inventory_adjustments(order_id);

CREATE INDEX IF NOT EXISTS idx_inventory_adjustments_sku_created_at
    ON inventory_adjustments(sku, created_at DESC);
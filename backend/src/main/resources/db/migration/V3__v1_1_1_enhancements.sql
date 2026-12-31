-- TN Police Canteen Online Ordering - v1.1.1 Additive Schema Migration (MySQL 8.0)
-- Preserves all existing v1.0.1 products, users, orders, and history safely.

ALTER TABLE products
    ADD COLUMN unit_type VARCHAR(10) NOT NULL DEFAULT 'UNIT',
    ADD COLUMN min_qty INT NOT NULL DEFAULT 1,
    ADD COLUMN step_qty INT NOT NULL DEFAULT 1,
    ADD COLUMN max_qty INT NOT NULL DEFAULT 100,
    ADD COLUMN base_unit_qty INT NOT NULL DEFAULT 1,
    ADD CONSTRAINT chk_products_unit_type CHECK (unit_type IN ('UNIT', 'WEIGHT', 'VOLUME')),
    ADD CONSTRAINT chk_products_qty_bounds CHECK (min_qty > 0 AND step_qty > 0 AND max_qty >= min_qty AND base_unit_qty > 0);

ALTER TABLE order_items
    ADD COLUMN unit_type VARCHAR(10) NOT NULL DEFAULT 'UNIT',
    ADD COLUMN base_unit_qty INT NOT NULL DEFAULT 1;

ALTER TABLE orders
    ADD COLUMN pickup_token_hash VARCHAR(64) NULL,
    ADD COLUMN pickup_token_display VARCHAR(64) NULL;

-- Update default checkout stock hold window to 5 minutes (editable in app_settings)
INSERT INTO app_settings (setting_key, setting_value, description)
VALUES ('stock_hold_minutes', '5', 'Minutes to hold stock during checkout before auto-release')
ON DUPLICATE KEY UPDATE
    setting_value = '5',
    description = 'Minutes to hold stock during checkout before auto-release';

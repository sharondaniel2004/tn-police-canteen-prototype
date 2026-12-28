-- Persist pickup code for authenticated owner until order is COLLECTED or CANCELLED
ALTER TABLE orders
    ADD COLUMN pickup_code_display VARCHAR(12) NULL AFTER pickup_code_hash;

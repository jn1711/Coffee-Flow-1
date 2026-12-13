-- Prerequisite: the shared orders table already has a status column.
ALTER TABLE orders ADD COLUMN order_status VARCHAR(32);

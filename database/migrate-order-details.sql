-- Run this once against an existing college_cafeteria database before deploying this version.
ALTER TABLE orders ADD COLUMN phone_number VARCHAR(20) NOT NULL DEFAULT '';
ALTER TABLE orders ADD COLUMN pickup_time TIME NOT NULL DEFAULT '12:00:00';
ALTER TABLE orders ADD COLUMN order_token VARCHAR(24) NULL;
UPDATE orders SET order_token=CONCAT('CT-',LPAD(id,8,'0')) WHERE order_token IS NULL;
ALTER TABLE orders MODIFY order_token VARCHAR(24) NOT NULL;
ALTER TABLE orders ADD UNIQUE KEY uq_orders_order_token (order_token);
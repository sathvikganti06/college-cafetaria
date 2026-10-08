CREATE DATABASE IF NOT EXISTS college_cafeteria CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE college_cafeteria;
CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, full_name VARCHAR(120) NOT NULL, roll_no VARCHAR(40) NOT NULL UNIQUE,
 email VARCHAR(190) NOT NULL UNIQUE, password_salt VARCHAR(32) NOT NULL, password_hash CHAR(64) NOT NULL, role ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT',
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS food_items (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(120) NOT NULL, description VARCHAR(255) NOT NULL,
 category ENUM('Breakfast','Lunch','Snacks') NOT NULL, price DECIMAL(8,2) NOT NULL, available BOOLEAN NOT NULL DEFAULT TRUE,
 image_key VARCHAR(40) NOT NULL DEFAULT 'meal'
);
CREATE TABLE IF NOT EXISTS cafeteria_settings (id TINYINT PRIMARY KEY, opening_time TIME NOT NULL, closing_time TIME NOT NULL);
INSERT IGNORE INTO cafeteria_settings(id,opening_time,closing_time) VALUES(1,'07:00:00','18:00:00');
CREATE TABLE IF NOT EXISTS orders (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, total DECIMAL(9,2) NOT NULL,
 payment_mode ENUM('Cash','UPI') NOT NULL, pickup_period ENUM('AM','PM') NOT NULL, pickup_time TIME NOT NULL, phone_number VARCHAR(20) NOT NULL, order_token VARCHAR(24) NOT NULL UNIQUE,
 status ENUM('Received','Preparing','Ready','Collected','Cancelled') NOT NULL DEFAULT 'Received',
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS order_items (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, order_id BIGINT NOT NULL, food_id BIGINT NOT NULL,
 quantity INT NOT NULL, unit_price DECIMAL(8,2) NOT NULL,
 FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
 FOREIGN KEY (food_id) REFERENCES food_items(id)
);
INSERT IGNORE INTO food_items (id,name,description,category,price,image_key) VALUES
(1,'Idli & sambar','Soft steamed idlis, bright sambar and coconut chutney.','Breakfast',35,'idli'),
(2,'Masala dosa','Crisp golden dosa filled with spiced potato.','Breakfast',55,'dosa'),
(3,'Vegetable upma','Warm semolina with vegetables, curry leaves and cashews.','Breakfast',40,'upma'),
(4,'South Indian veg meals','Rice, seasonal sides, dal, curd and pickle.','Lunch',85,'meals'),
(5,'Paneer rice bowl','Paneer tossed with peppers over fragrant rice.','Lunch',75,'paneer'),
(6,'Lemon rice','Tangy rice with roasted peanuts and curry leaves.','Lunch',55,'lemon'),
(7,'Samosa','Flaky pastry with a gently spiced potato filling.','Snacks',20,'samosa'),
(8,'Masala chai & puff','Fresh chai paired with a warm vegetable puff.','Snacks',35,'chai');
-- Local demo admin. Change the password after first login.
INSERT IGNORE INTO users(full_name,roll_no,email,password_salt,password_hash,role)
VALUES('Cafeteria Admin','ADMIN','admin@college.edu','cafeteria-admin-v1',SHA2(CONCAT('cafeteria-admin-v1',':','ADMIN@123'),256),'ADMIN');

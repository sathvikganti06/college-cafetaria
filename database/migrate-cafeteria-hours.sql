-- Run once against an existing college_cafeteria database.
CREATE TABLE IF NOT EXISTS cafeteria_settings (id TINYINT PRIMARY KEY, opening_time TIME NOT NULL, closing_time TIME NOT NULL);
INSERT IGNORE INTO cafeteria_settings(id,opening_time,closing_time) VALUES(1,'07:00:00','18:00:00');
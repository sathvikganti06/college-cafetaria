-- Apply once to an existing college_cafeteria database to set the requested admin account.
UPDATE users SET roll_no='ADMIN',email='admin@college.edu',password_salt='cafeteria-admin-v1',password_hash=SHA2(CONCAT('cafeteria-admin-v1',':','ADMIN@123'),256) WHERE id=(SELECT id FROM (SELECT id FROM users WHERE role='ADMIN' ORDER BY id LIMIT 1) AS existing_admin);
INSERT INTO users(full_name,roll_no,email,password_salt,password_hash,role)
SELECT 'Cafeteria Admin','ADMIN','admin@college.edu','cafeteria-admin-v1',SHA2(CONCAT('cafeteria-admin-v1',':','ADMIN@123'),256),'ADMIN'
WHERE NOT EXISTS(SELECT 1 FROM users WHERE role='ADMIN');
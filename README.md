# Campus Table — College Cafeteria Pre-Ordering

A Java 17 / JSP / Servlet pre-ordering application for students and cafeteria administrators. It targets Tomcat 9 (`javax.servlet`) and stores users, menu items, and orders in MariaDB/MySQL through JDBC.

## Included menu (INR)

| Category | Item | Price |
|---|---|---:|
| Breakfast | Idli & sambar | ₹35 |
| Breakfast | Masala dosa | ₹55 |
| Breakfast | Vegetable upma | ₹40 |
| Lunch | South Indian veg meals | ₹85 |
| Lunch | Paneer rice bowl | ₹75 |
| Lunch | Lemon rice | ₹55 |
| Snacks | Samosa | ₹20 |
| Snacks | Masala chai & puff | ₹35 |

Each menu item has a locally stored SVG illustration. Menu search and category filters are included.

## Local setup

1. For a fresh install, import `database/schema.sql` to create the `college_cafeteria` database, tables, eight menu items, and demo admin. For an existing install, first run `database/migrate-order-details.sql` once to add phone, pickup time, and unique order token columns, then run `database/migrate-admin-account.sql` and `database/migrate-cafeteria-hours.sql` to set the requested admin login and default daily hours.
2. This computer has a MySQL-compatible server listening on port 3306. Its `root` account rejected a blank password, so set your local database credentials in the Tomcat environment. Do not put the password in source files.
3. Build the WAR from this folder using IntelliJ's bundled Maven:

   ```powershell
   & "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" -DskipTests package
   ```

   The build output is `target\college-cafetaria-1.0.0.war`.
4. Tomcat 9.0.122 is installed at `C:\Users\KUMAR\AppData\Local\Programs\Apache Tomcat 9.0.122\apache-tomcat-9.0.122`. In PowerShell, set `CAFETERIA_DB_URL`, `CAFETERIA_DB_USER`, and `CAFETERIA_DB_PASSWORD` for the Tomcat process, then deploy and start it:

   ```powershell
   $env:CATALINA_HOME = "C:\Users\KUMAR\AppData\Local\Programs\Apache Tomcat 9.0.122\apache-tomcat-9.0.122"
   $env:CAFETERIA_DB_URL = "jdbc:mysql://localhost:3306/college_cafeteria?useSSL=false&serverTimezone=UTC"
   $env:CAFETERIA_DB_USER = "root"
   $env:CAFETERIA_DB_PASSWORD = ""
   Copy-Item ".\target\college-cafetaria-1.0.0.war" "$env:CATALINA_HOME\webapps\college-cafetaria.war"
   & "$env:CATALINA_HOME\bin\startup.bat"
   ```

   Replace the blank password assignment with your local database password before starting Tomcat. Then open `http://localhost:8080/college-cafetaria/`.

## Features

- Student registration and sign-in with a per-account random password salt.
- Menu grouped into Breakfast, Lunch, and Snacks; add to cart, change quantities, remove items, and view totals.
- Checkout collects a student contact phone, records Cash or UPI as the payment method due at pickup, and accepts a custom daily pickup time within cafeteria hours (default 7:00 AM–6:00 PM) in 15-minute increments. No payment gateway is connected.
- Database-backed orders with a unique counter token per order. The administrator queue shows contact and pickup details and refreshes every 10 seconds.
- Administrator dashboard with today and lifetime sales, order totals and status counts, student count, seven-day sales, popular items, searchable full order history, menu add/edit/enable/disable, and order status management.
- Responsive layout with original local SVG food illustrations.

Administrator login: username `ADMIN`, password `ADMIN@123`. This requested default is suitable only for the local demonstration; replace it before exposing the site beyond your trusted campus network. Student accounts continue to sign in with college email. Database connection settings are read from environment variables.
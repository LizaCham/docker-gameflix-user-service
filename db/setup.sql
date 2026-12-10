-- One-time MySQL setup. Run as root:   mysql -u root -p < db/setup.sql
-- Replace CHANGE_ME_DB_PASSWORD with your own password, and put the same value in
-- application-local.properties (spring.datasource.password). Don't commit the real one.

CREATE DATABASE IF NOT EXISTS gameflix;        -- the app's data
CREATE DATABASE IF NOT EXISTS gameflix_test;   -- used only by the automated tests

CREATE USER IF NOT EXISTS 'gameflix_app'@'localhost' IDENTIFIED BY 'CHANGE_ME_DB_PASSWORD';
GRANT ALL PRIVILEGES ON gameflix.*      TO 'gameflix_app'@'localhost';
GRANT ALL PRIVILEGES ON gameflix_test.* TO 'gameflix_app'@'localhost';
FLUSH PRIVILEGES;

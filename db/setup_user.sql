-- Run ONCE in MySQL Workbench while connected as root.
-- The password must match db.password in config.properties.
CREATE DATABASE IF NOT EXISTS lexiprint CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'lexiprint'@'localhost' IDENTIFIED BY 'change_me';
GRANT ALL PRIVILEGES ON lexiprint.* TO 'lexiprint'@'localhost';

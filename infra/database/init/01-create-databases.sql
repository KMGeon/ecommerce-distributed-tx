-- Create databases for each microservice
CREATE DATABASE IF NOT EXISTS KMG CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS tx_order CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS tx_point CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS tx_product CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Grant privileges to root user for all databases
GRANT ALL PRIVILEGES ON KMG.* TO 'root'@'%';
GRANT ALL PRIVILEGES ON tx_order.* TO 'root'@'%';
GRANT ALL PRIVILEGES ON tx_point.* TO 'root'@'%';
GRANT ALL PRIVILEGES ON tx_product.* TO 'root'@'%';

FLUSH PRIVILEGES;
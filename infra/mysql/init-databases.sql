CREATE DATABASE IF NOT EXISTS roastrush_auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS roastrush_product_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS roastrush_order_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS roastrush_payment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON roastrush_auth_db.* TO 'roastrush_user'@'%';
GRANT ALL PRIVILEGES ON roastrush_product_db.* TO 'roastrush_user'@'%';
GRANT ALL PRIVILEGES ON roastrush_order_db.* TO 'roastrush_user'@'%';
GRANT ALL PRIVILEGES ON roastrush_payment_db.* TO 'roastrush_user'@'%';
FLUSH PRIVILEGES;


# 🏗️ RoastRush — System Architecture & Deep-Dive

This document details the microservices architecture, core concurrency/idempotency workflows, data isolation, and production infrastructure of **RoastRush**.

---

## 1. High-Level Microservices Topology

```mermaid
flowchart TB
    Client["Web Storefront & Admin Portal<br/>(React 18 + Vite + TypeScript)"]
    Proxy["Caddy / Nginx Reverse Proxy<br/>(HTTPS, Gzip/Zstd, Security Headers)"]
    Gateway["API Gateway :8080<br/>(Spring Cloud Gateway, JWT RBAC, Redis Rate Limit, X-Trace-Id)"]

    subgraph Services["Core Domain Microservices (Java 17 • Spring Boot 3.4.4)"]
        Auth["auth-service :8081<br/>JWT, Refresh Rotation, Sessions, CRM, Wishlist"]
        Product["product-service :8082<br/>Catalog, SKUs, Redis Lua Flash Sale, Vouchers, S3"]
        Order["order-service :8083<br/>Cart, 15m Stock Reservation, Orders, Analytics, Audit"]
        Payment["payment-service :8084<br/>VNPay, VietQR, COD, Outbox, System Settings"]
    end

    subgraph Infra["Data, Messaging & Storage"]
        MySQL["MySQL 8.0 (4 Isolated DBs + Flyway)<br/>auth_db • product_db • order_db • payment_db"]
        Redis["Redis 7.4<br/>Lua Flash Sale • Rate Limit • Catalog Cache"]
        Kafka["Apache Kafka (KRaft)<br/>payment-events • order-events • DLQ"]
        MinIO["MinIO / S3 Object Storage<br/>Product Images"]
    end

    subgraph Obs["Observability Stack (profile: observability)"]
        Prom["Prometheus :9090<br/>Scrapes /actuator/prometheus + Alert Rules"]
        Graf["Grafana :3001<br/>Pre-provisioned Dashboards"]
    end

    Client --> Proxy --> Gateway
    Gateway --> Auth
    Gateway --> Product
    Gateway --> Order
    Gateway --> Payment

    Auth --> MySQL
    Product --> MySQL
    Product --> Redis
    Product --> MinIO
    Order --> MySQL
    Payment --> MySQL

    Order <--> Product
    Order <--> Payment
    Payment --> Kafka
    Kafka --> Order
    Kafka --> Auth

    Services --> Prom --> Graf
```

---

## 2. Core Engineering Workflows

### 2.1 High-Concurrency Flash Sale & 15-Minute Stock Reservation
1. Customer clicks **"Mua ngay giá Flash Sale"** on the storefront.
2. `order-service` calls `product-service` (`FlashSaleLuaEngine`) to execute an atomic Redis Lua script (`reserve_flashsale_stock.lua`) checking both per-customer quota and remaining Flash Sale stock in a single atomic operation (`0` oversell).
3. `order-service` persists an `OrderEntity` (`PENDING_PAYMENT`) and `StockReservationEntity` (`HOLDING`, `expiresAt = now + reservationTtlMinutes`).
4. If unpaid after the TTL window, the `@Scheduled(fixedDelay = 30000)` sweep expires overdue reservations, marks the order `EXPIRED`, and releases both catalog SKU stock and Flash Sale quota/stock.

### 2.2 Idempotent Payment & Outbox Settlement
1. Checkout sends `X-Idempotency-Key` when initiating **COD**, **VietQR**, or **VNPay**.
2. `payment-service` records `PaymentTransactionEntity` with a unique `idempotencyKey` constraint and verifies HMAC signatures on gateway callbacks (`HmacSignatureService`).
3. Confirmed settlements write to `SettlementOutboxEntity` and publish events to Apache Kafka (`roastrush.payment.events` with retry & Dead-Letter Queue `*.dlq`), updating order status in `order-service` and customer tier/spend metrics in `auth-service`.

---

## 3. Database Isolation & Flyway Migrations

`infra/mysql/init-databases.sql` provisions four independent schemas on MySQL 8.0 with service-specific Flyway history tables:

| Service | Database | Flyway History Table | Key Tables |
|---|---|---|---|
| `auth-service` | `roastrush_auth_db` | `flyway_schema_history_auth` | `users`, `refresh_tokens` (Active Sessions), `user_addresses`, `wishlist_items`, `password_reset_otps` |
| `product-service` | `roastrush_product_db` | `flyway_schema_history_product` | `products`, `product_skus` (`@Version`), `flash_sale_campaigns`, `flash_sale_items`, `vouchers`, `product_reviews`, `newsletter_subscribers` |
| `order-service` | `roastrush_order_db` | `flyway_schema_history_order` | `orders`, `order_items`, `stock_reservations`, `user_cart_items`, `admin_audit_logs` |
| `payment-service` | `roastrush_payment_db` | `flyway_schema_history_payment` | `payment_transactions`, `settlement_outbox`, `system_settings` |

---

## 4. Resilience, Security & Observability

- **API Gateway (`api-gateway`)**: Enforces JWT signature & `ROLE_ADMIN` RBAC on `/api/v1/admin/**` (`JwtGatewayGlobalFilter`), distributed Redis rate limiting (`GatewayRateLimitGlobalFilter`), HTTP security headers (`SecurityHeadersGlobalFilter`), and end-to-end `X-Trace-Id` / `X-Correlation-Id` injection (`TraceCorrelationGatewayFilter`).
- **Fault Tolerance**: Resilience4j `@CircuitBreaker` + HTTP timeouts on inter-service clients (`ProductServiceClient`, `DownstreamSettlementClient`).
- **Observability**: Micrometer Tracing Brave (`traceId`, `spanId`), Logback JSON logs via `logstash-logback-encoder` on `mysql`/`prod` profiles, `/actuator/prometheus` on all 5 services, and Prometheus alert rules (`RoastRushServiceDown`, `RoastRushHigh5xxRate`, `RoastRushHighP95Latency`, `RoastRushHikariPoolExhausted`).
- **Zero-Downtime & DR**: `server.shutdown: graceful` (`30s`), liveness/readiness probes, hardened non-root Docker images with `HEALTHCHECK`, Caddy automatic HTTPS (`infra/caddy/Caddyfile`), and `infra/scripts/backup-mysql.sh` / `restore-mysql.sh`.


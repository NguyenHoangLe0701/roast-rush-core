<div align="center">

# RoastRush — Flash Sale & Payment Engineering

**Backend & QA Showcase:** Spring Boot 3.4 microservices engineered for **high-concurrency Flash Sale inventory protection** and **idempotent, event-driven Payment settlement** — backed by full STLC test execution, k6 load testing, Docker fault injection, and Jira defect tracking.

<img src="docs/assets/roastrush-banner.jpg" alt="RoastRush Platform Banner" width="85%" />

![Java 17](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 3.4.4](https://img.shields.io/badge/Spring_Boot-3.4.4-6DB33F?style=flat-square&logo=spring-boot&logoColor=white)
![MySQL 8.0](https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Redis 7.4](https://img.shields.io/badge/Redis-7.4-DC382D?style=flat-square&logo=redis&logoColor=white)
![Apache Kafka](https://img.shields.io/badge/Kafka-KRaft-231F20?style=flat-square&logo=apachekafka&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit_5-Mockito-25A162?style=flat-square&logo=junit5&logoColor=white)
![Grafana k6](https://img.shields.io/badge/k6-Load_Testing-7D64FF?style=flat-square&logo=k6&logoColor=white)
![Postman](https://img.shields.io/badge/Postman-Newman-FF6C37?style=flat-square&logo=postman&logoColor=white)

[Architecture](ARCHITECTURE.md) · [QA Guides](docs/qa-guides/) · [k6 Scripts](k6/) · [Postman Suites](Postman/)

</div>

---

## Test Metrics & Visual Evidence

| Area | Verified Result |
| :--- | :--- |
| **Manual & E2E Execution** | `154 / 154` test cases executed (`100%`) — `131 Pass / 23 Fail` (`85.1%` pass rate) |
| **Flash Sale & Payment Scope** | `65` dedicated cases (`28` Flash Sale, `32` Payment, `5` Refund) + `17` Order reservation/state cases |
| **Automated Backend Tests** | `79` JUnit 5 / Mockito / integration tests (`61` targeting Flash Sale, Order & Payment) |
| **Concurrency Proof** | `100` concurrent threads competing for `10` items → `10` reserved, `90` got `409 Conflict`, **`0` oversells** |
| **Load & Rate-Limit Proof (k6)** | `30 VUs` Flash Sale + `20 VUs` Webhook Storm surfaced `45.34%` HTTP `500` (`p(95) = 824.96ms`); `SEC-008` rate limit passed (`20` allowed / `60` blocked `429`) |
| **Defect Tracking** | `21` real defects (`4 Critical`, `12 High`, `5 Medium`) logged in Jira (`RRC-5`–`RRC-25`) |

| QA Execution Dashboard (`154 / 154` Cases) | Jira Bug Board (`RRC-5`–`RRC-25`) |
| :---: | :---: |
| ![QA Execution Dashboard](docs/assets/dashboard-qa.png) | ![Jira Bug Board](docs/assets/jira-board.png) |
| *Module-level pass rates & `21` logged bugs* | *Severity-triaged defect lifecycle in Jira* |

| k6 Stress Test (`30 VUs` Flash Sale + `20 VUs` Webhook Storm) | k6 API Gateway Rate-Limit Proof (`SEC-008`) |
| :---: | :---: |
| ![k6 Load Test Summary](docs/assets/k6-load-summary.png) | ![k6 Rate Limit Test](docs/assets/k6-rate-limit.png) |
| *Surfaced `45.34%` HTTP `500` & `p(95) = 824.96ms` (`BUG-013 / RRC-17`)* | *`20` allowed, `60` blocked with `HTTP 429 Too Many Requests`* |

---

## Core Focus 1: High-Concurrency Flash Sale Engine

<p align="center">
  <img src="docs/assets/flashsale-flow.svg" alt="High-Concurrency Flash Sale &amp; 15m Hold Architecture" width="100%" />
</p>

### Backend Design
- **Atomic Redis Lua Scripts** ([`reserve_flashsale_stock.lua`](service/product-service/src/main/resources/scripts/reserve_flashsale_stock.lua), [`release_flashsale_stock.lua`](service/product-service/src/main/resources/scripts/release_flashsale_stock.lua)): validate remaining stock and per-customer anti-scalping quota (`maxPerCustomer`) atomically in a single Redis round-trip, returning `1` (reserved), `-1` (sold out), or `-2` (quota exceeded).
- **Database Safety Net** ([`FlashSaleItemRepository.java`](service/product-service/src/main/java/com/roastrush/product/domain/repository/FlashSaleItemRepository.java), [`BaseEntity.java`](service/common-lib/src/main/java/com/roastrush/common/entity/BaseEntity.java)): conditional SQL stock decrement (`WHERE remaining_stock >= :qty`) paired with JPA `@Version` optimistic locking.
- **15-Minute Stock Reservation & Auto-Release** ([`OrderReservationService.java`](service/order-service/src/main/java/com/roastrush/order/application/service/OrderReservationService.java)): creates a `HOLDING` reservation with a 15-minute TTL; a scheduled sweeper expires unpaid holds and restores both inventory and user quota.
- **Distributed Rate Limiting:** API Gateway enforces `20 req / 60s` on `POST /api/v1/orders/reserve` (`HTTP 429`).

### QA & Testing Verification
- **Concurrency & Quota Integration Tests** ([`FlashSaleConcurrencyIntegrationTest.java`](service/product-service/src/test/java/com/roastrush/product/FlashSaleConcurrencyIntegrationTest.java)): `ExecutorService` + `CountDownLatch` fires 100 simultaneous requests for 10 items (10 wins / 90 `409 Conflict` / `0` oversells), verifies `409 FLASH_SALE_QUOTA_EXCEEDED`, confirms quota restoration on release (`FLASH-028`), and asserts `401 Unauthorized` on unauthenticated calls.
- **Real-Infra MySQL 8 + Redis 7 Suite** ([`ProductMysqlRedisRealInfraTest.java`](service/product-service/src/test/java/com/roastrush/product/ProductMysqlRedisRealInfraTest.java)): validates Lua/DB coordination against live containers.
- **Load, Rate-Limit & Fault Injection:** k6 scenarios ([`flashsale-stress-test.js`](k6/flashsale-stress-test.js), [`rate-limit-test.js`](k6/rate-limit-test.js)), Postman collection ([`03_Flash_Sale.postman_collection.json`](Postman/collections/03_Flash_Sale.postman_collection.json)), and Docker Redis fault injection (`FLASH-019` key eviction, `FLASH-020` container stop).

---

## Core Focus 2: Idempotent Payment & Event-Driven Settlement

<p align="center">
  <img src="docs/assets/payment-flow.svg" alt="Idempotent Payment &amp; Event-Driven Outbox Settlement Architecture" width="100%" />
</p>

### Backend Design
- **Multi-Gateway Settlement** ([`PaymentWebhookService.java`](service/payment-service/src/main/java/com/roastrush/payment/application/service/PaymentWebhookService.java)): supports **VNPay** (HMAC-SHA512 IPN & return URL verification), **VietQR** (SePay/Casso webhook token auth), **MoMo**, and **COD**.
- **Idempotent Webhook Handling:** checks `X-Idempotency-Key` before settlement and recovers from concurrent unique-constraint races (`DataIntegrityViolationException`), returning `idempotentReplay: true` with zero double-charging.
- **Transactional Outbox + Apache Kafka (KRaft):** persists `SettlementOutboxEntity` in the same DB transaction as the payment update and dispatches `ORDER_PAID` / `ORDER_COD_CONFIRMED` events asynchronously with retry backoff (up to 10 attempts).
- **Financial Integrity & Refund Controls:** checks authoritative order status (`PENDING_PAYMENT`) and payable amount (`PAYMENT_AMOUNT_MISMATCH`), rejects tampered signatures (`401 PAYMENT_INVALID_SIGNATURE`), and enforces single-use `SUCCESS → REFUNDED` transitions (blocking double refunds with `409 PAYMENT_CANNOT_REFUND`).

### QA & Testing Verification
- **Automated Payment Tests** ([`PaymentWebhookIdempotencyTest.java`](service/payment-service/src/test/java/com/roastrush/payment/PaymentWebhookIdempotencyTest.java), [`PaymentWebhookMockitoUnitTest.java`](service/payment-service/src/test/java/com/roastrush/payment/PaymentWebhookMockitoUnitTest.java)): `16` JUnit 5 tests verifying valid/tampered HMAC-SHA512 signatures, duplicate replay safety (`countByIdempotencyKey == 1`), outbox persistence, disabled-provider rejection, and double-refund blocking.
- **Webhook Storm & API Suites:** k6 `webhook_idempotency_storm` (`20 VUs` sending identical VietQR callbacks concurrently) and Postman pairwise collection ([`05_Payment_Webhook_Refund.postman_collection.json`](Postman/collections/05_Payment_Webhook_Refund.postman_collection.json)).
- **Resilience & Fault Injection** ([`04_INFRA_FAULT_INJECTION_TESTING.md`](docs/qa-guides/04_INFRA_FAULT_INJECTION_TESTING.md)): Kafka downtime/recovery outbox verification (`FLASH-021`, `REL-004`), Poison Pill DLT test (`REL-005`), and `order-service` outage circuit-breaker check (`PAY-024`).

---

## Selected Defects Caught (Root-Cause Highlights)

| Bug / Jira | Severity | Domain | Finding & Status |
| :--- | :---: | :--- | :--- |
| `BUG-002` (`RRC-6`) | Critical | Security | Unauthenticated `POST /api/v1/flash-sales/reserve` returned `200 OK` → **Fixed & Verified** (`c10adfa`, JWT auth enforced + integration test added) |
| `BUG-013` (`RRC-17`) | Critical | Load / Perf | k6 `30 VUs` stress test produced `45.34%` HTTP `500` (`2,036 / 4,490` reqs) and `p(95) = 824.96ms` vs `< 600ms` SLO → *Tracked in Jira* |
| `BUG-008` (`RRC-12`) | High | Resilience | Stopping Redis caused `/flash-sales/reserve` to hang `> 10s` instead of failing fast with `503` → *Tracked in Jira* |
| `BUG-019` (`RRC-23`) | High | Cache | Evicting a Redis stock key returned false `409 FLASH_SALE_SOLD_OUT` while MySQL still held stock (missing warm-up fallback) → *Tracked in Jira* |
| `BUG-012` / `BUG-016` (`RRC-16` / `RRC-20`) | Med / High | Payment | Duplicate `X-Idempotency-Key` edge case (`PAY-020`) and missing webhook payload validation (`PAY-011`) → *Tracked in Jira* |
| `BUG-020` / `BUG-021` (`RRC-24` / `RRC-25`) | High | Kafka / Outbox | Kafka outage blocked webhooks synchronously; malformed event caused `SerializationException` retry loop instead of DLT routing → *Tracked in Jira* |

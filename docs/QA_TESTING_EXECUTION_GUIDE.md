# 🧪 Hướng dẫn Thực thi Kiểm thử & Ghi nhận Bug — RoastRush

Tài liệu này giải thích từng bước quy trình kiểm thử thực tế đã chạy trên dự án **RoastRush** (commit `cb5fb2c`), cách chạy lại từng loại test (**Docker/Flyway**, **Postman/Newman**, **JUnit 5**, **k6**) và các lỗi thật đã bắt được.

---

## 1. Tổng quan các lớp kiểm thử đã chạy

| Lớp kiểm thử | Công cụ | Mục tiêu | Kết quả thực tế |
| :--- | :--- | :--- | :--- |
| **1. Hạ tầng & Database Migration** | Docker Compose + MySQL 8.0 + Flyway | Kiểm tra khởi tạo schema sạch trên DB trống (`REL-007`) | **Pass** sau khi fix (`BUG-001` / `RRC-5` đã `Verified/Closed`) |
| **2. API Contract, BVA & Security** | Postman Desktop + Newman CLI (`Postman/`) | Bắt lỗi validate, 500, RBAC, IDOR, Mass Assignment, HMAC, E2E | **37 Pass**, **3 Fail** (`BUG-002`, `BUG-003`, `BUG-004`) |
| **3. Integration & Concurrency** | JUnit 5 (`.\mvnw.cmd test -B`) | Kiểm tra 100 thread săn Flash Sale, TTL 15p, Token Rotation, Idempotency | **34/34 tests Pass** (`0` failures, `0` errors) |
| **4. Performance / Load Test** | Grafana `k6` (`k6/load-test.js`) | Đo tải 30 VUs trong 40s, SLA `p(95) < 500ms`, `error rate < 1%` | **Pass** (`p(95) = 41.63ms`, `http_req_failed = 0%`) |

---

## 2. Chi tiết từng bước thực hiện (Step-by-Step)

### Bước 1: Khởi chạy hệ thống bằng Docker Compose
- **Lệnh chạy**:
  ```powershell
  docker compose up -d --build
  ```
- **Kiểm tra trạng thái container & Flyway**:
  ```powershell
  docker ps --format "table {{.Names}}\t{{.Status}}"
  ```
  - Lưu ý port trên máy local: API Gateway mở ở **`http://localhost:18080`**, Frontend ở **`http://localhost:5173`**, MySQL ở **`localhost:3307`**.
- **Bug đã bắt được ở bước này**:
  - **`BUG-001` (`RRC-5`, Critical — Data Integrity)**: Flyway migration fail trên MySQL 8.0 trống do `V4__voucher_constraints.sql` dùng cú pháp `ADD COLUMN IF NOT EXISTS` của MariaDB và thiếu `baseline-version: 0`. Đã được fix ở commit `cb5fb2c` và retest **Pass** (`failed = 0` trên cả 4 service).

---

### Bước 2: Chạy API & Security Testing bằng Postman / Newman
- **File sử dụng**:
  - Collection tổng hợp: `Postman/RoastRush_QA_BugHunter.postman_collection.json` (7 folder / 70 requests).
  - Hoặc chạy lẻ từng module trong `Postman/collections/01..07`.
  - Environment: `Postman/RoastRush.postman_environment.json` (`baseUrl = http://localhost:18080`, `adminEmail = admin@roastrush.vn`, `adminPassword = admin123456`).
- **Lệnh chạy tự động (Newman CLI)**:
  ```powershell
  npx newman run Postman/RoastRush_QA_BugHunter.postman_collection.json -e Postman/RoastRush.postman_environment.json --reporters cli
  ```
- **Các Bug thật đã bắt được ở bước này**:
  1. **`BUG-002` (`RRC-6`, Critical — Security — `FLASH-024`)**:
     `POST /api/v1/flash-sales/reserve` **không có JWT token vẫn trả `200 OK`** (`status: RESERVED`) thay vì `401 Unauthorized`.
  2. **`BUG-003` (`RRC-7`, High — Functional — `ORD-013`, `SEC-010`)**:
     Gửi JSON sai cú pháp (`{bad-json`) hoặc sai kiểu dữ liệu (`quantity: "abc"`) trả về **`500 Internal Server Error`** thay vì `400 Bad Request` (thiếu `@ExceptionHandler(HttpMessageNotReadableException.class)` trong `GlobalExceptionHandler`).
  3. **`BUG-004` (`RRC-8`, High — Functional — `PAY-025 / E2E 1.6`)**:
     `GET /api/v1/payments/status/{orderCode}` trả **`500 Internal Server Error`** khi `orderCode` rỗng hoặc chưa có giao dịch thay vì `400`/`404`.

---

### Bước 3: Chạy JUnit 5 Integration & Concurrency Tests
- **Lệnh chạy**:
  ```powershell
  cd d:\Workspace\RoastRush\service
  .\mvnw.cmd test -B
  ```
- **Kết quả chi tiết từng module (`34/34` Pass)**:
  - `auth-service` (**12/12 Pass**): `AuthControllerIntegrationTest` (11), `AuthRateLimitFilterTest` (1 — `AUTH-014` brute force 429).
  - `product-service` (**9/9 Pass**): `FlashSaleConcurrencyIntegrationTest` (9 — `FLASH-008` 100 thread đồng thời cho 10 sản phẩm không oversell, `FLASH-006` quota user, Voucher lifecycle).
  - `order-service` (**6/6 Pass**): `OrderReservationIntegrationTest` (6 — `FLASH-001`, `FLASH-013` sweep hết hạn TTL, `ORD-009` Admin bulk status).
  - `payment-service` (**5/5 Pass**): `PaymentWebhookIdempotencyTest` (5 — `PAY-004/005` VNPay, `PAY-007/019` chống double settlement, `PAY-014` tamper chữ ký, `REF-001` refund).
  - `api-gateway` (**2/2 Pass**): `ApiGatewayApplicationTest` (2 — routes & RBAC sanitization).

---

### Bước 4: Chạy Load Test bằng `k6` (`PERF-002`)
- **Lệnh chạy**:
  ```powershell
  k6 run k6/load-test.js -e TARGET_URL=http://localhost:18080/api/v1/products -e PEAK_VUS=30
  ```
- **Kết quả đo được (từ `report.json`)**:
  - Tổng request: **`1,299`** (30 VUs, 40 giây, 0 interrupted).
  - **`p(95)` latency**: **`41.63 ms`** (đạt chuẩn `< 500 ms`).
  - **`avg` latency**: **`20.58 ms`**.
  - **`http_req_failed`**: **`0%`** (`roastrush_errors = 0.077%` < `1%`).

---

## 3. Lưu ý khi tiếp tục test phần còn lại
1. **Khi fix xong `BUG-002`, `BUG-003`, `BUG-004`**:
   - Rebuild Docker (`docker compose up -d --build`) rồi chạy lại Newman / Postman để verify.
   - Kéo ticket từ `To Do` → `In Progress` → `In Review` → `Done` trên **Jira (`RRC`)** và cập nhật `Verified/Closed` trên tab **`Bug Log`** của Google Sheets.
2. **Các nhóm nên chạy tiếp**:
   - Chạy nốt các case mới (`AUTH-021..024`, `CAT-006..009`) trên Postman.
   - Chạy Playwright UI E2E cho Frontend (`http://localhost:5173`).
   - Chạy Fault Injection thủ công (`FLASH-020`, `FLASH-021` — tắt Redis/Kafka khi đang chạy).

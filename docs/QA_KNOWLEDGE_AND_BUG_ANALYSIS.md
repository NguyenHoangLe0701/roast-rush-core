# 📚 Tổng hợp Kiến thức QA & Phân tích Chi tiết 9 Bug Thực tế — RoastRush

Tài liệu này tổng hợp toàn bộ kiến thức kiểm thử phần mềm đã áp dụng vào dự án **RoastRush** (từ lý thuyết cốt lõi đến thực chiến bắt lỗi), kèm phân tích chi tiết **cách test**, **nguyên nhân gốc (Root Cause)** và **hướng khắc phục** cho cả **9 Bug (`BUG-001` → `BUG-009` / `RRC-5` → `RRC-13`)**.

---

## PHẦN 1: CÁC KHÁI NIỆM KIỂM THỬ CỐT LÕI

### 1. Unit Testing vs Integration Testing vs Mockito

| Tiêu chí | Unit Testing | Integration Testing |
| :--- | :--- | :--- |
| **Mục tiêu** | Test **1 class hoặc 1 hàm nhỏ** cô lập hoàn toàn | Test **nhiều tầng phối hợp với nhau** (Controller → Security → Service → Repository → DB/Redis) |
| **Khởi động Spring / DB?** | **Không** (chạy thuần Java/JUnit 5) | **Có** (`@SpringBootTest`, `@AutoConfigureMockMvc`, H2/MySQL/Redis) |
| **Tốc độ** | Siêu nhanh (~0.5–1 giây) | Chậm hơn (~10–25 giây để boot Spring Context) |
| **Ví dụ trong `RoastRush`** | `AuthRateLimitFilterTest`, `AuthTokenSecurityUnitTest` (`AUTH-009`, `AUTH-012`) | `AuthControllerIntegrationTest`, `FlashSaleConcurrencyIntegrationTest`, `OrderReservationIntegrationTest`, `OrderStateEdgeCaseTest`, `PaymentWebhookIdempotencyTest`, `ApiGatewayApplicationTest` |

- **Mockito là gì?**
  - Mockito là thư viện tạo **đối tượng giả (`@Mock`)** trong Java. Khi viết Unit Test cho `OrderService` mà không muốn gọi thật tới MySQL hay cổng VNPay, ta dùng Mockito để quy định trước hành vi:
    ```java
    when(paymentGateway.charge(...)).thenThrow(new SocketTimeoutException("Gateway timeout"));
    ```
  - Nhờ vậy ta test được các ca khó (timeout, lỗi mạng, lỗi DB giữa chừng) chỉ trong vài mili-giây.

---

### 2. Các kỹ thuật thiết kế Test Case đã áp dụng

1. **BVA (Boundary Value Analysis — Phân tích giá trị biên)**:
   - Bug rất hay nằm ở **ranh giới đúng/sai**. Thay vì thử số ngẫu nhiên, ta test ngay sát biên:
     - Mật khẩu tối thiểu 8 ký tự (`AUTH-004`): test **7 ký tự** (`400`) vs **8 ký tự** (`200`).
     - Voucher `ROAST50K` tối thiểu `500.000đ` (`ORD-008`): test **`499.999đ`** (`400`) vs **`500.000đ`** (`200`).
     - Phân trang (`CAT-005`): `page = -1`, `size = 100000`.
     - Tràn kiểu dữ liệu (`ORD-013`): `quantity = "abc"`, `2147483648`.
2. **Decision Table (Bảng quyết định) & Pairwise (Tổ hợp cặp)**:
   - **Decision Table (`ORD-014..017`)**: Kết hợp nhiều điều kiện nghiệp vụ (Đơn `>= 500k` hay `< 500k`, có Voucher hợp lệ hay không, hàng thường hay Flash Sale).
   - **Pairwise (`PAY-029..032`)**: Giảm số lượng tổ hợp khổng lồ xuống còn 4 bộ đại diện phủ đủ 4 cổng thanh toán (`COD`, `MOMO`, `VNPAY`, `VIETQR`) × loại đơn × Voucher.
3. **State Transition (Chuyển đổi trạng thái)**:
   - Kiểm tra vòng đời hợp lệ (`PENDING_PAYMENT → PAID → ROASTING_PACKING → SHIPPING → DELIVERED`) và **chặn chuyển trạng thái bất hợp lệ** (nhảy cóc `PENDING_PAYMENT → SHIPPING`, hoặc hủy đơn đã `DELIVERED`).
4. **Concurrency & Load Testing (`JUnit` + `k6`)**:
   - **JUnit `ExecutorService` + `CountDownLatch`** (`FLASH-008`): Cho 100 thread bắn cùng 1 mili-giây vào 10 sản phẩm → kiểm tra tồn kho không bao giờ âm.
   - **`k6` Load & Spike (`PERF-001`, `PERF-002`, `PERF-004`)**: Đo độ trễ **`p(95)`** (95% request phải nhanh hơn ngưỡng `500ms`) và **`error rate`** (`< 1%`) khi có `30 VUs` đến `100 VUs` truy cập đồng thời.
5. **Fault Injection (Chủ động gây lỗi hạ tầng — `FLASH-020`)**:
   - Tạm dừng container Redis/Kafka trong lúc hệ thống đang chạy để xem API có fail-fast/fallback an toàn không hay bị treo/mất dữ liệu.
6. **Manual vs Automation**:
   - **Automation (Postman/Newman, JUnit 5, k6)**: Dùng cho API lặp đi lặp lại, regression, concurrency, tải cao.
   - **Manual**: Dùng cho kiểm tra bằng mắt/thao tác tay như `SEC-011` (soi `docker logs` tìm password/token rò rỉ), `FLASH-020` (tắt/bật container), hoặc kiểm tra trải nghiệm UI (`UI-001..004`).

---

## PHẦN 2: PHÂN TÍCH CHI TIẾT 9 BUG THẬT ĐÃ BẮT ĐƯỢC

### `BUG-001` (`RRC-5`) — Flyway migration fail trên MySQL 8.0 trống
- **TC ID**: `REL-007` | **Severity**: `Critical` | **Category**: `Data Integrity` | **Trạng thái**: **`Verified/Closed`** (Fix commit: `cb5fb2c`)
- **Cách test**: Chạy `docker compose up -d` với database `roast_rush_db` trống hoàn toàn và kiểm tra bảng `flyway_schema_history_*`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng cả 4 service migrate thành công (`success = 1`), thực tế cả 4 service crash khi boot (`failed = 1`).
- **Tại sao ra lỗi?**:
  1. File `V4__voucher_constraints.sql` dùng cú pháp `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` (chỉ có ở MariaDB, **MySQL 8.0 báo lỗi cú pháp**).
  2. Cả 4 microservice dùng chung schema `roast_rush_db` với `baseline-on-migrate: true` (mặc định baseline version `1`), nên service chạy sau thấy DB đã có bảng liền bỏ qua file `V1__init_*.sql` của chính nó.
- **Cách fix (đã xong)**: Bỏ `IF NOT EXISTS` trong `ALTER TABLE` và đặt `baseline-version: 0` trong `application.yml`.

---

### `BUG-002` (`RRC-6`) — Reserve Flash Sale không cần JWT Token
- **TC ID**: `FLASH-024` | **Severity**: `Critical` | **Category**: `Security` | **Trạng thái**: `Open`
- **Cách test**: Dùng Postman/Newman gửi `POST /api/v1/flash-sales/reserve` **không kèm header `Authorization`**.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `401 Unauthorized`; thực tế trả về **`200 OK`** (`"Giữ suất Flash Sale thành công."`, `status: RESERVED`, trừ tồn kho thật).
- **Tại sao ra lỗi?**: Cấu hình `SecurityConfig` (hoặc Gateway route) đang để `permitAll()` cho `/api/v1/flash-sales/**` mà chưa tách riêng `GET` (public xem danh sách) với `POST /reserve`, `/release` (bắt buộc đăng nhập).
- **Hướng fix**: Chỉ mở `permitAll()` cho `GET /api/v1/flash-sales/**`; mọi `POST /api/v1/flash-sales/reserve` và `/release` bắt buộc `.authenticated()`, đồng thời lấy `userId` từ JWT chứ không tin hoàn toàn vào body client gửi lên.

---

### `BUG-003` (`RRC-7`) — API trả `500` khi gửi JSON sai cú pháp hoặc sai kiểu dữ liệu
- **TC ID**: `ORD-013`, `SEC-010` | **Severity**: `High` | **Category**: `Functional` | **Trạng thái**: `Open`
- **Cách test**:
  1. Gửi `{bad-json` vào `POST /api/v1/auth/login`.
  2. Gửi `{"quantity": "abc"}` vào `POST /api/v1/orders/reserve`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400 Bad Request`; thực tế trả về **`500 Internal Server Error`** (`COMMON_INTERNAL_ERROR`).
- **Tại sao ra lỗi?**: Spring Boot ném `HttpMessageNotReadableException` khi Jackson không parse được JSON, nhưng `GlobalExceptionHandler` chưa có `@ExceptionHandler(HttpMessageNotReadableException.class)` nên rơi vào handler `Exception` chung (trả `500`).
- **Hướng fix**: Thêm `@ExceptionHandler(HttpMessageNotReadableException.class)` trong `GlobalExceptionHandler` trả về HTTP `400 Bad Request` với thông báo `"Dữ liệu JSON không hợp lệ hoặc sai kiểu dữ liệu."`.

---

### `BUG-004` (`RRC-8`) — `GET /api/v1/payments/status/{orderCode}` trả `500` khi không có giao dịch / rỗng
- **TC ID**: `PAY-025 (E2E 1.6)` | **Severity**: `High` | **Category**: `Functional` | **Trạng thái**: `Open`
- **Cách test**: Gửi `GET /api/v1/payments/status/` (rỗng) hoặc truyền `orderCode` chưa khởi tạo giao dịch thanh toán.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400` hoặc `404 Not Found`; thực tế trả về **`500 Internal Server Error`**.
- **Tại sao ra lỗi?**: Endpoint hoặc service throw `NoSuchElementException` / `RuntimeException` không được map sang `AppException(NOT_FOUND)` khi tìm không thấy `PaymentTransaction`, hoặc thiếu route xử lý path rỗng.
- **Hướng fix**: Ném `AppException` với mã lỗi `404 NOT_FOUND` khi không tìm thấy giao dịch theo `orderCode`.

---

### `BUG-005` (`RRC-9`) — Admin đặt tồn kho âm (`stock = -1`) vẫn trả `200 OK`
- **TC ID**: `ADM-003` | **Severity**: `High` | **Category**: `Data Integrity` | **Trạng thái**: `Open`
- **Cách test**: Đăng nhập Admin, gửi `PATCH /api/v1/admin/skus/{productId}/stock` với body `{"stock": -1}`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400 Bad Request`; thực tế trả về **`200 OK`** (ghi nhận tồn kho âm).
- **Tại sao ra lỗi?**: Request DTO hoặc controller cập nhật tồn kho SKU thiếu annotation `@Min(0)` (hoặc thiếu kiểm tra `if (stock < 0)` trong service).
- **Hướng fix**: Thêm `@Min(value = 0, message = "Tồn kho không được âm.")` vào DTO và bật `@Valid` ở controller.

---

### `BUG-006` (`RRC-10`) — Import CSV thiếu file multipart trả `500`
- **TC ID**: `CAT-009` | **Severity**: `Medium` | **Category**: `Functional` | **Trạng thái**: `Open`
- **Cách test**: Đăng nhập Admin, gửi `POST /api/v1/admin/products/import` nhưng không đính kèm field `file`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400 Bad Request`; thực tế trả **`500 Internal Server Error`**.
- **Tại sao ra lỗi?**: Thiếu `@ExceptionHandler` cho `MissingServletRequestPartException` và `MultipartException` trong `GlobalExceptionHandler`.
- **Hướng fix**: Bổ sung handler cho 2 exception trên trong `GlobalExceptionHandler` trả `400 Bad Request`.

---

### `BUG-007` (`RRC-11`) — Thu hồi session không tồn tại trả `401` thay vì `400/404`
- **TC ID**: `AUTH-023` | **Severity**: `Medium` | **Category**: `Functional` | **Trạng thái**: `Open`
- **Cách test**: Dùng JWT hợp lệ gọi `DELETE /api/v1/users/sessions/non-existent-session-999`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400` hoặc `404 Not Found`; thực tế trả **`401 Unauthorized`**.
- **Tại sao ra lỗi?**: Service dùng chung `AuthErrorCode` mang HTTP `401` cho trường hợp không tìm thấy `sessionId` trong DB thay vì mã lỗi `404 Not Found`.
- **Hướng fix**: Trả về `404 Not Found` (hoặc `400`) khi `sessionId` không tồn tại hoặc không thuộc về user đang đăng nhập.

---

### `BUG-008` (`RRC-12`) — Khi Redis tắt, API `reserve` bị treo > 10s (Timeout) thay vì fail-fast `503`
- **TC ID**: `FLASH-020` | **Severity**: `High` | **Category**: `Resilience` | **Trạng thái**: `Open`
- **Cách test**: Chạy `docker stop roastrush-redis`, rồi gọi `POST /api/v1/flash-sales/reserve` với timeout `10s`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng API trả lỗi nhanh `503 Service Unavailable` (hoặc fallback) trong 1–2 giây; thực tế request **treo cứng quá 10 giây (`TimeoutError`)**.
- **Tại sao ra lỗi?**: Cấu hình Redis/Redisson timeout mặc định quá dài và chưa bọc **Circuit Breaker / TimeLimiter (Resilience4j)** để ngắt mạch nhanh khi Redis mất kết nối.
- **Hướng fix**: Giảm `spring.data.redis.timeout` (vd `1000ms–2000ms`) và cấu hình Resilience4j Circuit Breaker / fallback trả `503 Service Unavailable` khi Redis sập.

---

### `BUG-009` (`RRC-13`) — Cho phép chuyển trạng thái nhảy cóc `PENDING_PAYMENT` → `SHIPPING`
- **TC ID**: `ORD-011` | **Severity**: `High` | **Category**: `Functional` | **Trạng thái**: `Open`
- **Cách test**: Viết JUnit 5 `OrderStateEdgeCaseTest.invalidJumpPendingToShipping_isRejected`: tạo đơn mới (`PENDING_PAYMENT`, `paidAt = null`), rồi gọi `PATCH /api/v1/admin/orders/{orderCode}/status` với `{"status": "SHIPPING"}`.
- **Thực tế vs Kỳ vọng**: Kỳ vọng `400/409` từ chối; thực tế trả **`200 OK`** và đổi đơn thành `SHIPPING` dù chưa hề thanh toán!
- **Tại sao ra lỗi?**: Hàm `updateOrderStatus` trong `order-service` chỉ gán trực tiếp `order.setStatus(newStatus)` mà **không kiểm tra bảng chuyển trạng thái hợp lệ (State Machine)**.
- **Hướng fix**: Tạo hàm `OrderStatus.canTransitionTo(OrderStatus next)` kiểm tra chặt chẽ: `PENDING_PAYMENT` chỉ được sang `PAID` / `CANCELLED` / `EXPIRED`; chỉ `PAID` mới sang `ROASTING_PACKING`, rồi mới sang `SHIPPING` → `DELIVERED`.

---

## PHẦN 3: TỔNG KẾT SỐ LIỆU & KẾ HOẠCH NGÀY MAI

- **Tổng kết Ngày 1 (17/12/2026 — Chạy test & Săn bug)**:
  - Đã chạy **`98/154` test cases (`63,6%`)**: **`90 Pass`**, **`8 Fail`**, Pass rate **`91,8%`**.
  - Đã bắt và log đủ **`9 Bug thật`** (`2 Critical`, `5 High`, `2 Medium`) trên Jira (`RRC-5`..`RRC-13`) và Google Sheets (`Bug Log`), phủ đều 4 nhóm: `Data Integrity`, `Security`, `Functional`, `Resilience`.
- **Kế hoạch Ngày 2 (18/12/2026 — Fix & Retest)**:
  1. Fix lần lượt `RRC-6` → `RRC-13` (mỗi bug 1 commit rõ ràng gắn mã `RRC-xx`).
  2. Rebuild Docker (`docker compose up -d --build`) và chạy lại **Newman + JUnit 5 (`OrderStateEdgeCaseTest`)**.
  3. Cập nhật `Retest Status = Pass`, `Bug Log = Verified/Closed`, và kéo `RRC-6` → `RRC-13` sang **`Done`** trên Jira.

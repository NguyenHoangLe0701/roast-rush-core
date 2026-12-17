# 🛡️ Chiến lược Kiểm thử Bảo mật API theo OWASP API Top 10 — RoastRush

Tài liệu này mô tả chuẩn kiểm thử bảo mật (API Security Testing) cho nền tảng **RoastRush**, kết hợp giữa **SAST** (SonarCloud) và **DAST** (Postman/Newman, JUnit 5, k6), ánh xạ trực tiếp với bộ Test Case (`Test Case Suite`) và Jira (`RRC`).

---

## 1. Ma trận Kiểm thử theo OWASP API Security Top 10 (2023)

| Nhóm OWASP | Rủi ro mục tiêu | Kịch bản kiểm thử thực tế | Công cụ | TC ID liên quan |
| :--- | :--- | :--- | :--- | :--- |
| **API1:2023** — Broken Object Level Authorization (BOLA / IDOR) | User A đọc, sửa hoặc hủy đơn hàng / reservation của User B | Dùng **2 JWT thật (User A & User B)**: User B tạo đơn/reservation → User A gọi `GET /orders/{orderCode_B}`, `POST /orders/{orderCode_B}/cancel`, `POST /reservations/{id_B}/cancel` → kỳ vọng `403/404`, DB của User B không đổi | Postman, JUnit 5 | `SEC-003`, `SEC-004` |
| **API2:2023** — Broken Authentication | Brute-force mật khẩu, giả mạo JWT, dùng lại refresh token đã thu hồi | - Bắn **26 request/60s** vào `/api/v1/auth/login` (`AuthRateLimitFilter` ngưỡng 25) → `429`<br>- Sửa payload JWT (đổi `role`/`userId`) → `401`<br>- Dùng lại refresh token cũ hoặc bắn 2 request refresh song song | Postman, JUnit 5, k6 | `AUTH-011`, `AUTH-012`, `AUTH-014`, `AUTH-020` |
| **API3:2023** — Broken Object Property Level Authorization | Mass Assignment, giả mạo giá từ client, lộ trường nhạy cảm | - Gửi `POST /auth/register` kèm `"role": "ADMIN"`, `"memberTier": "ROASTER_VIP"` → `GET /auth/me` & DB phải giữ `CUSTOMER`<br>- Gửi `POST /orders/reserve` kèm `"totalPayableVnd": 1` → server bỏ qua giá client, tính theo giá DB<br>- Kiểm tra response `/auth/me` không lộ `passwordHash` | Postman, JUnit 5 | `SEC-009`, `SEC-012`, `AUTH-019` |
| **API4:2023** — Unrestricted Resource Consumption | Spam API làm quá tải DB/Redis/RAM | - Vượt ngưỡng rate limit tại API Gateway (`429`)<br>- Pagination Abuse: gọi `GET /admin/products?page=-1&size=100000` → trả `400` hoặc giới hạn max page size, không lỗi `500`/OOM | Postman, k6 | `SEC-007`, `SEC-008`, `CAT-005` |
| **API5:2023** — Broken Function Level Authorization (RBAC) | User thường (`CUSTOMER`) gọi API quản trị (`ADMIN`) | Dùng JWT `CUSTOMER` gọi `/api/v1/admin/orders`, `POST /admin/vouchers`, `PATCH /admin/orders/{code}/status` → bắt buộc trả `403 Forbidden` | Postman | `SEC-001`, `SEC-002`, `ADM-006`, `ADM-008` |
| **API8:2023** — Security Misconfiguration & Injection / Webhook Spoofing | Giả mạo IPN thanh toán, SQL Injection, XSS, lộ stack trace / mật khẩu trong log | - Sửa **1 ký tự** trong `amount` hoặc `signature` của VNPay/MoMo IPN → từ chối `400/401/403`, không đổi trạng thái Order/Payment<br>- Gửi `' OR '1'='1` vào search, `<script>alert(1)</script>` vào trường text<br>- Gây lỗi input để kiểm tra response không chứa stack trace; kiểm tra `docker logs` không in `password`/`Bearer` | Postman, JUnit 5, Manual | `SEC-005`, `SEC-006`, `SEC-010`, `SEC-011`, `PAY-006`, `PAY-014`, `PAY-027` |

---

## 2. Tiêu chuẩn Production Thực tế Cần Đảm bảo

1. **Tách biệt DTO và Entity (Chống Mass Assignment)**:
   - Không bind trực tiếp JPA Entity vào `@RequestBody`; mọi API tạo/cập nhật phải nhận Request DTO chỉ chứa các trường được phép.
2. **Xác thực chữ ký Webhook an toàn**:
   - Dùng `MessageDigest.isEqual(...)` (so sánh constant-time) cho `HMAC-SHA256` / `HMAC-SHA512` của MoMo & VNPay; luôn kiểm tra chéo `amount` trong IPN với `amountVnd` trong DB trước khi đánh dấu `PAID`.
3. **Rate Limiting phân tán khi chạy nhiều instance**:
   - Ở môi trường production/multi-replica, bật Redis-backed rate limit tại API Gateway (`app.gateway.rate-limit.redis-enabled=true`) thay vì chỉ dùng `ConcurrentHashMap` trong RAM.
4. **Sanitize Log & Error Response**:
   - `GlobalExceptionHandler` trả lỗi chuẩn hóa (`ApiResponse`), không trả stack trace, tên bảng SQL hoặc đường dẫn nội bộ ra client.
   - Không log raw `password`, `JWT`, `refreshToken`, `secretKey`.

---

## 3. Quy trình Tự động hóa 2 Lớp (SAST + DAST) trong CI/CD

- **Lớp 1 — SAST (Static Application Security Testing)**:
  - **SonarCloud** tự động quét mã nguồn Java/TypeScript mỗi khi push/tạo PR để phát hiện lỗ hổng bảo mật tĩnh, hardcoded secrets (`Gitleaks` / `Jasypt`), và code smells.
- **Lớp 2 — DAST (Dynamic API Security Testing)**:
  - Chạy **JUnit 5 Security & Integration Tests** (`mvn test`) cho luồng 2-user IDOR, HMAC spoofing, token rotation.
  - Chạy **Newman** với bộ collection trong `Postman/collections/` (`01_Auth_Security`, `04_Order_Voucher_Fulfillment`, `05_Payment_Webhook_Refund`, `06_Admin_RBAC`) và xuất báo cáo HTML làm Artifact trên GitHub Actions.

---

## 4. Quy trình Ghi nhận & Trình bày Bằng chứng

1. Khi chạy test phát hiện lỗ hổng bảo mật:
   - Ghi trạng thái **`Fail`** vào tab **`Test Case Suite`** trên Google Sheets kèm link bằng chứng.
   - Tạo ticket loại **`Bug`** trên **Jira (`RRC`)** với mức độ ưu tiên `P1 / Critical-High`.
   - Ghi vào tab **`Bug Log`** với **`Bug Category = Security`** để **`Dashboard QA`** thống kê minh bạch.
2. Khi đưa vào Portfolio / CV:
   - Trình bày ngắn gọn theo kết quả thực tế: *"Thiết kế & thực thi bộ kiểm thử bảo mật API theo OWASP API Top 10 (IDOR 2-user isolation, Mass Assignment, HMAC Webhook Spoofing, Rate Limiting 429, Log Sanitization), kết hợp SAST (SonarCloud) trong GitHub Actions CI/CD."*

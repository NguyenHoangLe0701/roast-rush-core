# Hướng Dẫn Smoke Test & Thực Thi 10 Test Case Manual — RoastRush

Tài liệu này được thiết kế bám sát quy trình **Quality Engineering (QE)**: thực hiện **Smoke Test** xác nhận môi trường ổn định trước khi đi vào **10 kịch bản kiểm thử thủ công (Manual / Fault Injection / SQL / UI)**, lưu giữ **Bằng chứng (Evidence)** có thể truy vết và cập nhật **Google Sheets + Jira (`RRC`)**.

---

## Phần A: Smoke Test Checklist (5 Phút Trước Khi Test Sâu)

> **Mục đích Smoke Test:** Xác nhận các dịch vụ cốt lõi đã khởi động khỏe (`healthy`), luồng chính không chết (`500` / trắng trang) trước khi tốn thời gian test chi tiết.

1. **Kiểm tra 13 Docker Containers đang chạy:**
   ```powershell
   docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
   ```
   - Kỳ vọng: `api-gateway`, `auth-service`, `product-service`, `order-service`, `payment-service`, `mysql`, `redis`, `kafka`, `frontend` đều `Up (healthy)`.

2. **Kiểm tra Health & UI nhanh:**
   - Storefront: `http://localhost:5173/` -> Tải trang chủ bình thường, hiển thị `ROASTRUSH`, không màn hình trắng.
   - API Gateway Health: `http://localhost:18080/actuator/health` -> `{"status":"UP"}`.
   - Catalog API: `http://localhost:18080/api/v1/products?page=0&size=5` -> `200 OK`, có danh sách sản phẩm.
   - Playwright Smoke (tự động):
     ```powershell
     cd d:\Workspace\RoastRush\frontend
     npx playwright test e2e/qa-comprehensive.spec.ts -g "UI-SMOKE-01"
     ```

---

## Phần B: Hướng Dẫn Test Tay 10 Case Manual Còn Lại

### Quy tắc lưu Bằng chứng (Test Evidence)
- Tạo thư mục: `d:\Workspace\RoastRush\docs\evidence\`
- Đặt tên file theo mã Test Case:
  - Ảnh chụp UI / DevTools / Kafka UI: `EVD-<TC_ID>.png` (ví dụ: `EVD-UI-004.png`)
  - Log terminal / kết quả query SQL: `EVD-<TC_ID>.txt` (ví dụ: `EVD-REL-004.txt`)

---

### Nhóm 1: UI & Nghiệp vụ Thanh toán / Hoàn kho

#### 1. `UI-004` — Đồng hồ giữ hàng 15 phút hiển thị đúng *(Dòng 112)*
- **Các bước:**
  1. Mở `http://localhost:5173/flash-sale`, đăng nhập tài khoản Customer (`qa.customer@roastrush.io` / `Test@1234`).
  2. Bấm **Săn ngay** 1 sản phẩm Flash Sale rồi chuyển sang `/checkout`.
  3. Quan sát đồng hồ đếm ngược 15 phút (`14:59...`).
  4. Ép bản ghi giữ hàng vừa tạo hết hạn trong MySQL:
     ```powershell
     docker exec -it roastrush-mysql mysql -uroastrush -proastrush123 roast_rush_order -e "UPDATE stock_reservations SET expires_at = NOW() - INTERVAL 1 MINUTE ORDER BY created_at DESC LIMIT 1;"
     ```
  5. Bấm **F5** tải lại trang `/checkout`.
- **Kỳ vọng:** Hiển thị đúng thời gian đếm ngược; khi hết hạn phải thông báo hết hạn và **vô hiệu hóa nút thanh toán**.
- **Bằng chứng:** `EVD-UI-004-active.png`, `EVD-UI-004-expired.png`.

#### 2. `PAY-018` — VietQR chuyển dư tiền *(Dòng 68)*
- **Các bước:**
  1. Tạo 1 đơn hàng mới ở trạng thái `PENDING_PAYMENT` (ví dụ tổng tiền `250,000đ`), ghi lại `orderCode` (dạng `RR-XXXXXX`).
  2. Gửi request qua Postman tới `POST http://localhost:18080/api/v1/payments/webhooks/vietqr` với header `Authorization: Apikey roastrush_vietqr_sepay_webhook_token_2026` và body có `"content": "Thanh toan <orderCode>"`, `"transferAmount": 300000` (cao hơn đơn `50,000đ`).
  3. Kiểm tra DB:
     ```powershell
     docker exec -it roastrush-mysql mysql -uroastrush -proastrush123 roast_rush_payment -e "SELECT order_code, provider, status, amount_vnd FROM payment_transactions ORDER BY created_at DESC LIMIT 3;"
     ```
- **Kỳ vọng:** Xử lý có kiểm soát (`PAID` + ghi nhận đúng số tiền `300,000đ` / chờ đối soát), không crash `500`.
- **Bằng chứng:** `EVD-PAY-018.png` / `EVD-PAY-018.txt`.

#### 3. `PAY-012` — Webhook thành công đến sau khi reservation đã hết hạn *(Dòng 62)*
- **Các bước:**
  1. Chọn 1 đơn hàng có `stock_reservations.status = 'EXPIRED'`.
  2. Gửi webhook thanh toán thành công (`POST /api/v1/payments/webhook` hoặc `vietqr`) cho `orderCode` đó.
  3. Kiểm tra trạng thái đơn trong DB `roast_rush_order`:
     ```powershell
     docker exec -it roastrush-mysql mysql -uroastrush -proastrush123 roast_rush_order -e "SELECT o.order_code, o.status AS order_status, r.status AS res_status FROM orders o LEFT JOIN stock_reservations r ON o.order_code = r.order_code ORDER BY o.created_at DESC LIMIT 5;"
     ```
- **Kỳ vọng:** Không bán vượt tồn kho / xử lý hoàn tiền hoặc đối soát.
- **Lưu ý:** Nếu thấy đơn vẫn bị nhảy sang `PAID` dù reservation đã `EXPIRED`, đây là tái hiện của **`BUG-015` (Jira `RRC-19`)** — ghi `Fail` và link tới `BUG-015 (RRC-19)`.

#### 4. `REF-005` — Hoàn kho khi hoàn tiền *(Dòng 79)*
- **Các bước:**
  1. Kiểm tra tồn kho hiện tại của sản phẩm Flash Sale:
     ```powershell
     docker exec -it roastrush-mysql mysql -uroastrush -proastrush123 roast_rush_product -e "SELECT id, product_name, remaining_stock, sold_quantity FROM flash_sale_items;"
     ```
  2. Tạo & thanh toán thành công 1 đơn Flash Sale (`PAID`).
  3. Đăng nhập Admin (`admin@roastrush.vn` / `admin123456`) -> vào `/admin` thực hiện **Hoàn tiền (Refund)** cho giao dịch đó.
  4. Chạy lại câu `SELECT` trên để kiểm tra `remaining_stock`.
- **Kỳ vọng:** Đơn chuyển `REFUNDED` và tồn kho được cộng trả lại đúng số lượng đã mua.

---

### Nhóm 2: Hạ tầng, Redis TTL, Circuit Breaker & Flyway

#### 5. `REL-008` — Khởi động lại service khi migration đã chạy *(Dòng 104)*
- **Các bước:**
  ```powershell
  docker compose restart product-service order-service
  docker compose logs --tail=60 product-service
  ```
- **Kỳ vọng:** Dịch vụ khởi động lại bình thường (`healthy`), Flyway không chạy lại migration cũ và không báo lỗi checksum.
- **Bằng chứng:** `EVD-REL-008.txt`.

#### 6. `FLASH-019` — Redis key hết hạn nhưng DB còn giữ chỗ *(Dòng 44)*
- **Các bước:**
  1. Tạo 1 reservation Flash Sale (`HOLDING`).
  2. Tìm và xóa key giữ kho trong Redis:
     ```powershell
     docker exec -it roastrush-redis redis-cli KEYS "*flashsale*"
     docker exec -it roastrush-redis redis-cli DEL "<ten_key>"
     ```
  3. Chờ job quét hết hạn của `order-service` hoặc thử reserve lại, đối chiếu tồn kho giữa Redis và MySQL (`flash_sale_items`).
- **Kỳ vọng:** Hệ thống đưa dữ liệu về nhất quán, kho không bị kẹt.

#### 7. `PAY-024` — Cổng thanh toán / Downstream timeout (Circuit Breaker) *(Dòng 74)*
- **Các bước:**
  1. Tạm dừng `order-service`: `docker compose stop order-service`
  2. Gọi `POST http://localhost:18080/api/v1/payments/initiate` qua Postman.
  3. Xem log `docker compose logs --tail=40 payment-service`, sau đó bật lại: `docker compose start order-service`.
- **Kỳ vọng:** Phản hồi lỗi có kiểm soát trong thời gian giới hạn, không treo request vô hạn, Circuit Breaker hoạt động đúng cấu hình.

---

### Nhóm 3: Fault Injection với Kafka & Outbox

#### 8. `FLASH-021` & `REL-004` — Tắt Kafka, tạo đơn/thanh toán rồi bật lại Kafka *(Dòng 46 & 100)*
- **Các bước:**
  1. Dừng Kafka: `docker compose stop kafka`
  2. Tạo đơn hàng & gửi webhook thanh toán thành công.
  3. Kiểm tra bảng Outbox trong MySQL:
     ```powershell
     docker exec -it roastrush-mysql mysql -uroastrush -proastrush123 roast_rush_payment -e "SELECT id, order_code, status, attempts, last_error FROM settlement_outbox ORDER BY created_at DESC LIMIT 5;"
     ```
  4. Bật lại Kafka: `docker compose start kafka`
  5. Chờ 20–30 giây, chạy lại câu `SELECT` trên và kiểm tra Kafka UI (`http://localhost:8090`, topic `order-events`).
- **Kỳ vọng:** Khi Kafka tắt, event nằm an toàn ở `settlement_outbox` (`PENDING`); khi Kafka bật lại, Outbox Relay tự động gửi bù thành công, không mất event và không gửi trùng.
- **Bằng chứng:** `EVD-REL-004.txt` + `EVD-REL-004-kafka-ui.png`.

#### 9. `REL-005` — Consumer lỗi: retry rồi chuyển vào Dead-Letter Queue (DLQ) *(Dòng 101)*
- **Các bước:**
  1. Mở Kafka UI (`http://localhost:8090`) -> Topic `order-events` -> bấm **Produce Message**.
  2. Gửi 1 message cố tình gây lỗi (ví dụ JSON sai cấu trúc hoặc `{"eventType":"ORDER_PAID","orderCode":"RR-INVALID-999"}`).
  3. Quan sát log `order-service`:
     ```powershell
     docker compose logs -f order-service
     ```
  4. Kiểm tra topic `order-events-dlt` trên Kafka UI.
- **Kỳ vọng:** Consumer retry đủ số lần (`attempts = 4` theo `@RetryableTopic`) rồi chuyển message lỗi vào `order-events-dlt`, không làm kẹt các message hợp lệ khác.
- **Bằng chứng:** `EVD-REL-005-dlq.png`.

---

## Phần C: Ghi Nhận Kết Quả & Đánh Giá Release (Sau Khi Test Xong)

1. **Cập nhật Google Sheets (`Test Case Suite`):**
   - Điền cột **Actual Result** kèm tên file bằng chứng (`EVD-...`).
   - Chọn **Status**: `Pass` hoặc `Fail`.
2. **Nếu phát hiện lỗi mới:**
   - Tạo ticket **Bug** trên Jira (`RRC`), đính kèm ảnh/log bằng chứng.
   - Ghi tiếp `BUG-019...` vào tab **`Bug Log`** kèm link Jira.
3. **Kết luận Release (Go / No-Go) cho Test Summary Report:**
   - Đối chiếu với **Exit Criteria** trong `Test Plan`: `100% P1 Pass` và `0 Critical/High Bug mở`.
   - Với số lượng bug `Critical` & `High` hiện tại đang mở (trước khi fix ngày mai), đánh dấu trạng thái Release Readiness là **NO-GO** và liệt kê các bug chặn release (`RRC-14`, `RRC-15`, `RRC-17`, `RRC-18`, `RRC-19`, `RRC-20`, ...).

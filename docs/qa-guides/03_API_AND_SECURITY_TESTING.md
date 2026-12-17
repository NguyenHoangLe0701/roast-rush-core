# 03. Hướng Dẫn Test Tay: API, Test Design (BVA / Decision Table / Pairwise) & Security

## 1. Test API bằng Postman (từ cơ bản đến nâng cao)
1. Import toàn bộ các collection trong `d:\Workspace\RoastRush\Postman\collections\` và file môi trường `RoastRush.postman_environment.json`.
2. Chọn Environment **`RoastRush - Local Docker`** ở góc trên bên phải Postman.
3. Chạy theo thứ tự `01_Auth_Security` -> `02_Catalog` -> `03_Flash_Sale` -> `04_Order` -> `05_Payment` -> `06_Admin` -> `07_E2E_Flows`.

---

## 2. Cách áp dụng các kỹ thuật Test Design khi test tay

### A. Boundary Value Analysis (BVA — Giá trị biên)
Luôn thử 3 điểm quanh ngưỡng giới hạn: `min - 1`, `min`, `max`, `max + 1`:
- **Ví dụ Voucher `GEISHA10` (`minOrderVnd = 1,000,000đ`):**
  - Gửi `orderSubtotalVnd = 999999` -> phải từ chối (`400 VOUCHER_INVALID`).
  - Gửi `orderSubtotalVnd = 1000000` -> phải chấp nhận (`200 SUCCESS`).
- **Ví dụ Flash Sale (`remaining_stock = 10`):**
  - Mua `10` -> thành công, tồn còn `0`.
  - Mua `11` -> phải từ chối (`409 FLASH_SALE_SOLD_OUT`), không trừ DB.

### B. State Transition (Chuyển trạng thái)
Vẽ vòng đời trạng thái và cố tình gọi API **đi ngược** hoặc **nhảy cóc**:
- Đơn đang `PENDING_PAYMENT` -> thử gọi API Admin đổi thẳng sang `DELIVERED` (`ORD-011`) -> kỳ vọng bị chặn `400/409`.
- Đơn đã `DELIVERED` -> thử hủy đơn (`ADM-005`) -> kỳ vọng bị chặn `409`.
- Reservation đã `EXPIRED` -> thử thanh toán hoặc xác nhận COD (`PAY-002`, `FLASH-015`, `PAY-012`) -> kỳ vọng bị chặn.

### C. Decision Table & Pairwise
- **Decision Table:** Liệt kê bảng các điều kiện kết hợp (`Subtotal >= 500k` x `Voucher hợp lệ` x `Hàng thường/Flash Sale`) rồi kiểm tra đủ từng cột Rule (`ORD-014`..`ORD-017`).
- **Pairwise:** Thay vì test hết `4 x 2 x 2 = 16` tổ hợp thanh toán, chỉ cần test 4 tổ hợp đại diện phủ 100% các cặp (`PAY-029`..`PAY-032`).

---

## 3. Hướng dẫn tự test tay Security (OWASP API Top 10)
1. **IDOR / BOLA:** Đăng nhập User A lấy `accessToken` của A, sau đó gọi `GET /api/v1/orders/<orderCode_cua_User_B>` -> phải trả `403` hoặc `404` (nếu trả `200` là lỗ hổng IDOR nghiêm trọng).
2. **RBAC / Privilege Escalation:** Dùng token `CUSTOMER` gọi `POST /api/v1/admin/vouchers` hoặc `PATCH /api/v1/admin/orders/...` -> phải trả `403 Forbidden`.
3. **Mass Assignment:** Khi gọi `POST /api/v1/auth/register`, chèn thêm `"role": "ADMIN"` vào JSON -> đăng nhập lại kiểm tra `user.role` phải vẫn là `CUSTOMER`.
4. **XSS:** Nhập `<img src=x onerror="alert(1)">` vào tên/địa chỉ nhận hàng -> xem trên UI (trang Đơn hàng / Admin) xem có bị bật popup không.
5. **Webhook Spoofing:** Gửi `POST /api/v1/payments/webhook` sửa 1 ký tự trong `signature` hoặc `amountVnd` -> phải bị từ chối `401/403` (`PAYMENT_INVALID_SIGNATURE`).

# 01. Hướng Dẫn Test Tay: Smoke Test & Sanity Test — RoastRush

## 1. Phân biệt nhanh để không nhầm khi đi phỏng vấn
- **Smoke Test ("Test xem hệ thống có bốc khói không"):** Chạy nhanh 3–5 phút ngay sau khi bật Docker hoặc deploy bản build mới. Mục tiêu: kiểm tra các thành phần sống còn (DB, Redis, Gateway, Frontend, trang chủ, đăng nhập) có hoạt động không. Nếu Smoke Fail -> **Dừng test ngay**, báo Dev sửa môi trường/build.
- **Sanity Test:** Chạy hẹp vào **1 luồng cụ thể vừa được Dev sửa lỗi hoặc thêm tính năng** (ví dụ: Dev vừa sửa bug `BUG-015` chặn thanh toán khi hết hạn -> chỉ test nhanh luồng thanh toán hết hạn để xem đã ổn chưa trước khi chạy Regression toàn bộ).

---

## 2. Các bước tự tay thực hiện Smoke Test (5 phút)

### Bước 1: Kiểm tra hạ tầng Docker
Mở PowerShell tại `d:\Workspace\RoastRush` và chạy:
```powershell
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```
- **Cách đọc kết quả:** Toàn bộ `roastrush-mysql`, `roastrush-redis`, `roastrush-kafka`, `roastrush-api-gateway`, `roastrush-auth-service`, `roastrush-product-service`, `roastrush-order-service`, `roastrush-payment-service`, `roastrush-frontend` phải ở trạng thái `Up (healthy)`.
- **Nếu có container `unhealthy` hoặc `Exited`:** Chạy `docker compose logs --tail=50 <tên-service>` để tìm dòng `ERROR` đầu tiên.

### Bước 2: Kiểm tra Health Endpoint của API Gateway
Mở trình duyệt hoặc Postman gọi:
- `GET http://localhost:18080/actuator/health` -> Kỳ vọng `HTTP 200`, `{"status":"UP"}`.
- `GET http://localhost:18080/api/v1/products?page=0&size=5` -> Kỳ vọng `HTTP 200`, trả về danh sách sản phẩm.

### Bước 3: Kiểm tra giao diện chính (Storefront Smoke)
1. Mở `http://localhost:5173/`, nhấn **F12** mở Chrome DevTools -> chọn tab **Console** và **Network**.
2. Kiểm tra:
   - Trang chủ hiển thị logo `ROASTRUSH`, danh sách sản phẩm, ảnh tải đầy đủ.
   - Tab **Console** không có lỗi đỏ (`Uncaught TypeError`, `ReferenceError`).
   - Tab **Network** không có request nào trả `500 Internal Server Error`.
3. Đăng nhập thử bằng tài khoản Customer (`qa.customer@roastrush.io` / `Test@1234`) -> vào được bình thường.

---

## 3. Cách xử lý khi gặp lỗi ở vòng Smoke Test
1. **Không đi tiếp vào test chi tiết** nếu trang trắng hoặc API trả `500` hàng loạt.
2. Copy `traceId` từ JSON lỗi (ví dụ `"traceId": "6b23..."`) -> chạy `docker compose logs --tail=100 | Select-String "<traceId>"` để lấy nguyên nhân gốc.
3. Chụp ảnh tab Network + Console, báo ngay cho Dev hoặc ghi nhận vào ticket chặn (Blocker).

# 02. Hướng Dẫn Test Tay: UI/UX, Functional & Kiểm Tra Dữ Liệu SQL — RoastRush

## 1. Nguyên tắc vàng khi test tay UI
> **Không bao giờ chỉ nhìn giao diện báo "Thành công" rồi kết luận Pass.** Một QE chuẩn phải kiểm tra đồng thời 3 lớp: **Giao diện (UI) + Mạng (DevTools Network) + Cơ sở dữ liệu (MySQL)**.

---

## 2. Quy trình test tay từng bước

### A. Kiểm tra Form & Validation (Ví dụ: `AUTH-016`, `UI-001`)
1. Mở trang cần test (`/login`, `/register`, `/checkout`), bật **F12 -> tab Network** (bật nút *Preserve log*).
2. Nhập dữ liệu sai hoặc để trống trường bắt buộc (email sai định dạng, bỏ trống địa chỉ giao hàng, số lượng `0` hoặc âm).
3. Bấm Submit và quan sát:
   - Có thông báo lỗi inline rõ ràng bằng tiếng Việt cạnh ô nhập không?
   - **Kiểm tra tab Network:** Có request `POST` nào bị bắn xuống server khi dữ liệu chưa hợp lệ không? (Nếu form vẫn bắn API rác xuống server -> lỗi validation phía FE).

### B. Kiểm tra Responsive trên Mobile (Ví dụ: `BUG-018`)
1. Bấm **F12** -> bấm biểu tượng điện thoại (**Toggle Device Toolbar**, phím tắt `Ctrl+Shift+M`).
2. Chọn thiết bị **iPhone SE / iPhone 12 Pro (`375x812`)**.
3. Cuộn từ đầu trang tới cuối trang, thử kéo ngang màn hình:
   - Nếu xuất hiện thanh cuộn ngang hoặc thành phần bị tràn ra ngoài khung (`document.documentElement.scrollWidth > window.innerWidth`) -> **Lỗi Responsive**.
   - **Bằng chứng:** Chụp ảnh màn hình + mở Console gõ `document.documentElement.scrollWidth - window.innerWidth` để ghi chính xác số pixel bị tràn (ví dụ: tràn `111px`).

### C. Kiểm tra Đồng hồ giữ hàng 15 phút (`UI-004`)
1. Đăng nhập -> thêm hàng Flash Sale -> vào `/checkout` để tạo reservation.
2. Quan sát đồng hồ đếm ngược (`14:59...`).
3. Để không phải ngồi chờ 15 phút khi test tay, mở PowerShell ép bản ghi mới nhất hết hạn trong MySQL:
   ```powershell
   docker exec -it roastrush-mysql mysql -uroot -proastrush_root_2026 roast_rush_db -e "UPDATE stock_reservations SET expires_at = NOW() - INTERVAL 1 MINUTE ORDER BY created_at DESC LIMIT 1;"
   ```
4. Bấm **F5** lại trang `/checkout` -> kiểm tra xem giao diện có thông báo hết hạn và khóa nút thanh toán không.

---

## 3. Các câu SQL kiểm tra dữ liệu thực tế (DB Verification)
Mở kết nối MySQL nhanh trong Docker:
```powershell
docker exec -it roastrush-mysql mysql -uroot -proastrush_root_2026 roast_rush_db
```
Một số câu query dùng thường xuyên sau khi thao tác trên UI:
- **Kiểm tra đơn hàng & giữ chỗ vừa tạo:**
  ```sql
  SELECT o.order_code, o.status AS order_status, o.total_payable_vnd, r.status AS res_status, r.expires_at
  FROM orders o
  LEFT JOIN stock_reservations r ON o.order_code = r.order_code
  ORDER BY o.created_at DESC LIMIT 5;
  ```
- **Kiểm tra tồn kho sản phẩm thường & Flash Sale:**
  ```sql
  SELECT id, sku_code, available_stock FROM product_skus LIMIT 10;
  SELECT id, product_name, remaining_stock, sold_quantity FROM flash_sale_items;
  ```
- **Kiểm tra giao dịch thanh toán & Outbox:**
  ```sql
  SELECT order_code, provider, status, amount_vnd FROM payment_transactions ORDER BY created_at DESC LIMIT 5;
  SELECT id, order_code, status, attempts FROM settlement_outbox ORDER BY created_at DESC LIMIT 5;
  ```

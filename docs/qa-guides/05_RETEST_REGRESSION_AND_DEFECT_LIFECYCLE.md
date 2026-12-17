# 05. Hướng Dẫn Xử Lý Lỗi, Log Bug Chuẩn Jira, Retest & Regression — RoastRush

## 1. Khi phát hiện lỗi trong lúc test tay, bạn làm gì theo thứ tự?

### Bước 1: Khoanh vùng lỗi (UI vs API vs DB vs Infra)
- **Nếu lỗi hiển thị / validation / tràn khung trên web:** Bấm **F12 -> Console & Network** chụp ảnh màn hình. Xem request API trả `200` hay `4xx`/`5xx`.
  - API `200` đúng dữ liệu nhưng giao diện sai -> **Lỗi Frontend**.
  - API trả `500` hoặc `200` sai logic -> **Lỗi Backend**.
- **Nếu API trả `500`:** Lấy `traceId` trong JSON response rồi tra log Docker:
  ```powershell
  docker compose logs --tail=100 | Select-String "<traceId>"
  ```
- **Kiểm tra DB:** Chạy `SELECT` trong MySQL (`roast_rush_db`) để xem dữ liệu thực tế có bị sai lệch không.

### Bước 2: Lưu bằng chứng (Test Evidence)
- Đặt tên file thống nhất theo mã Test Case / Bug ID trong `d:\Workspace\RoastRush\docs\evidence\`:
  - Ảnh màn hình: `EVD-UI-004.png`, `EVD-BUG-018.png`
  - Log / Output SQL: `EVD-REL-004.txt`

### Bước 3: Log Bug lên Jira (`RRC`) & Google Sheets (`Bug Log`)
Một ticket Bug đạt chuẩn phải có đủ **6 thông tin**:
1. **Summary:** Ngắn gọn theo format `[BUG-xxx][TC_ID] Mô tả ngắn lỗi xảy ra`
2. **Environment:** Chạy ở đâu, commit nào (ví dụ: `Docker Local (localhost:18080), commit cb5fb2c`)
3. **Steps to Reproduce:** Các bước đánh số 1, 2, 3 để Dev làm theo là tái hiện được ngay
4. **Expected Result vs Actual Result:** So sánh rõ điều đáng ra phải xảy ra và điều thực tế bị lỗi
5. **Severity & Priority:** Phân biệt rõ:
   - *Severity (Mức nghiêm trọng):* `Critical` (mất tiền, oversell, 500 hàng loạt), `High` (sai nghiệp vụ/state), `Medium` (UI/validation phụ), `Low`.
   - *Priority (Độ ưu tiên sửa):* `P1` (sửa ngay), `P2`, `P3`.
6. **Evidence / Root Cause Trace:** Đính kèm ảnh chụp, `traceId`, hoặc dòng code/SQL gây lỗi.

---

## 2. Quy trình Retest & Regression sau khi Dev sửa lỗi
1. **Retest (Kiểm tra lại đúng bug đó):**
   - Kéo code mới hoặc rebuild Docker (`docker compose up -d --build <service>`).
   - Thực hiện lại đúng các bước trong *Steps to Reproduce* của ticket Jira.
   - Nếu hết lỗi: Chụp ảnh xác nhận -> cập nhật Jira sang **Done** -> đổi trạng thái trên tab `Bug Log` thành **`Verified/Closed`** và cập nhật Test Case từ `Fail` -> **`Pass`**.
   - Nếu vẫn lỗi: Comment bằng chứng mới vào Jira và đẩy lại cho Dev (**Reopen**).
2. **Regression Testing (Kiểm thử hồi quy):**
   - Chạy lại các bộ tự động để chắc chắn việc sửa bug không làm hỏng tính năng cũ:
     ```powershell
     # 1. Regression Backend (JUnit 5 + Mockito + Integration)
     cd d:\Workspace\RoastRush\service
     .\mvnw.cmd test -B

     # 2. Regression UI/E2E (Playwright)
     cd d:\Workspace\RoastRush\frontend
     npx playwright test

     # 3. Regression Performance (k6)
     k6 run -e API_BASE_URL=http://localhost:18080 -e PEAK_VUS=30 d:\Workspace\RoastRush\k6\flashsale-stress-test.js
     ```

---

## 3. Đánh giá Release Readiness (Go / No-Go) cho Test Summary Report
Kiểm tra **Exit Criteria** trong `Test Plan`:
- Tỷ lệ thực thi = `100%` (`154/154`)
- `100% P1 Pass` và **`0 Critical / High Bug` đang mở**
- Nếu vẫn còn Critical/High Bug ở trạng thái `Open` -> Kết luận **`NO-GO`** (chưa đạt điều kiện release) và liệt kê danh sách ticket Jira đang chặn.

# RoastRush — Postman QA Bug-Hunter Suite

Bộ Postman Collection + Environment được thiết kế bám sát từng `TC ID` trong file Google Sheets **Roast Rush Core - QA Test Management & Bug Report**, dùng để bắt bug nhanh khi build tính năng mới hoặc đổi database.

## 1. Cấu trúc thư mục
- `RoastRush.postman_environment.json`: Biến môi trường dùng chung, trỏ về API Gateway (`http://localhost:8080`).
- `RoastRush_QA_BugHunter.postman_collection.json`: Collection tổng hợp gồm đầy đủ **6 folder / 55 requests** nếu muốn chạy toàn bộ 1 lần.
- `collections/`: Tách riêng từng module thành các file độc lập để chạy lẻ khi chỉ sửa 1 service:
  1. `01_Auth_Security.postman_collection.json` (15 requests)
  2. `02_Catalog_Pagination.postman_collection.json` (6 requests)
  3. `03_Flash_Sale.postman_collection.json` (6 requests)
  4. `04_Order_Voucher_Fulfillment.postman_collection.json` (11 requests)
  5. `05_Payment_Webhook_Refund.postman_collection.json` (5 requests)
  6. `06_Admin_RBAC.postman_collection.json` (12 requests)
  7. `07_E2E_Flows.postman_collection.json` (15 requests — 3 luồng End-to-End chạy nối tiếp)

## 2. Cách sử dụng nhanh trên Postman Desktop
1. Mở Postman → **Import** file `RoastRush.postman_environment.json` cùng các file collection bạn muốn chạy (từng module trong `collections/` hoặc file tổng hợp).
2. Ở góc trên bên phải, chọn Environment **`RoastRush - Local Docker`**.
3. Kiểm tra `customerEmail` / `adminEmail` trong Environment khớp với tài khoản thật trong DB của bạn (hoặc chạy `AUTH-001` để đăng ký tài khoản test mới).
4. Bấm **Run** theo folder/collection. Nếu test **FAIL**, ghi `TC ID` + response thực tế vào tab `Test Case Suite` và tạo ticket bên **Jira (`RRC`)** + **`Bug Log`**.

## 3. Chạy tự động bằng Newman (CLI)
Chạy toàn bộ:
```bash
npx newman run Postman/RoastRush_QA_BugHunter.postman_collection.json -e Postman/RoastRush.postman_environment.json --reporters cli
```
Hoặc chạy riêng từng module (ví dụ chỉ test `Auth & Security`):
```bash
npx newman run Postman/collections/01_Auth_Security.postman_collection.json -e Postman/RoastRush.postman_environment.json --reporters cli
```

> Lưu ý: Các test case **Concurrency** bắn 100 request đồng thời (`FLASH-008`, `PAY-008`) và **Fault Injection** (`FLASH-020`, `FLASH-021`) nên chạy bằng **JUnit 5** và **k6** (trong thư mục `k6/`).

---

## 4. Kết quả thực thi thực tế (Postman Runner Showcase)

> *(Ghi chú: Thả 2 ảnh chụp Postman vào `docs/assets/qa-showcase/` theo đúng tên file bên dưới để GitHub tự hiển thị)*

| Collection Runner (7 Suites) | Automated Assertions (`pm.test`) |
| :---: | :---: |
| ![Postman Runner](../docs/assets/qa-showcase/postman-runner.png) | ![Postman Assertions](../docs/assets/qa-showcase/postman-assertions.png) |
| *Chạy tự động 92 requests qua 7 collections trên Docker Local* | *Kiểm tra HTTP status, cấu trúc JSON, RBAC & chữ ký HMAC* |


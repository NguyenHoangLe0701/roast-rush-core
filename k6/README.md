# RoastRush — k6 Performance & Rate-Limit Testing

Thư mục chứa các kịch bản kiểm thử hiệu năng (**Load / Stress Test**) và kiểm thử giới hạn tần suất (**Rate Limiting**) bằng **Grafana k6**.

## 1. Danh sách kịch bản
- `flashsale-stress-test.js`: Mô phỏng **30–500 VUs** săn Flash Sale đồng thời + **20 VUs** gửi Webhook thanh toán trùng lặp (`Idempotency Storm`).
- `rate-limit-test.js`: Kiểm thử giới hạn tần suất **SEC-008** (80 requests / 5 VUs vào `POST /api/v1/orders/reserve`, kỳ vọng chặn bằng HTTP `429 Too Many Requests` sau ngưỡng 20 reqs/60s).
- `load-test.js`: Kiểm thử tải cơ bản trên Storefront (`p(95) < 500ms`, `error rate < 1%`), xuất kết quả ra `report.json`.

## 2. Cách chạy trên Docker Local
```powershell
# Chạy Load Test 30 VUs (PERF-003)
k6 run -e API_BASE_URL=http://localhost:18080 -e PEAK_VUS=30 k6/flashsale-stress-test.js

# Chạy Rate Limit Test (SEC-008)
k6 run -e API_BASE_URL=http://localhost:18080 k6/rate-limit-test.js
```

## 3. Kết quả đo thực tế (30 VUs)
| Kịch bản | Chỉ số chính | Kết quả thực tế | Bug phát hiện |
| :--- | :--- | :--- | :--- |
| **`PERF-003`** (`flashsale-stress-test.js`, 30 VUs) | `p(95)` / `server_5xx_rate` | `p(95) = 824.96ms`, `45.34%` HTTP `500` (`2036/4490` requests) | `BUG-013` (`RRC-17`) |
| **`SEC-008`** (Reserve Rate Limit, 80 reqs / 5 VUs) | HTTP `429` | 20 requests qua, **60 requests bị chặn `429 Too Many Requests`** | Pass |
| **`SEC-007`** (General API Rate Limit, 150 reqs) | HTTP `429` | `150/150` trả `200 OK` (`0` lần `429`) | `BUG-017` (`RRC-21`) |

---

## 4. Hình ảnh kết quả (k6 Showcase)

> *(Ghi chú: Thả 2 ảnh chụp terminal k6 vào `docs/assets/` theo đúng tên file bên dưới để GitHub tự hiển thị)*

| k6 Load Test Summary (`30 VUs`) | API Gateway Rate Limit (`429`) |
| :---: | :---: |
| ![k6 Load Summary](../docs/assets/k6-load-summary.png) | ![k6 Rate Limit](../docs/assets/k6-rate-limit.png) |
| *`flashsale-stress-test.js`: phát hiện 45.34% HTTP 500 trên reserve & webhook* | *Kiểm tra ngưỡng 429 trên `/api/v1/orders/reserve` (`SEC-008`)* |

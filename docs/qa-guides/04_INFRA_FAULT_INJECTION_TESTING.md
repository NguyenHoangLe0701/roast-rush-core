# 04. Hướng Dẫn Test Tay: Sự Cố Hạ Tầng (Fault Injection — Redis, Kafka, Circuit Breaker, Flyway)

> **Mục tiêu:** Kiểm tra hệ thống xử lý thế nào khi các thành phần hạ tầng (Redis, Kafka, Service phụ thuộc) gặp sự cố đột ngột — liệu dữ liệu tiền và tồn kho có bị mất hoặc kẹt không?

---

## 1. Test Redis mất key / hết hạn khi DB vẫn còn hàng (`FLASH-019`)
1. Kiểm tra tồn kho trong MySQL:
   ```powershell
   docker exec -it roastrush-mysql mysql -uroot -proastrush_root_2026 roast_rush_db -e "SELECT id, remaining_stock FROM flash_sale_items;"
   ```
2. Xem key trong Redis và xóa thử 1 key giữ kho:
   ```powershell
   docker exec -it roastrush-redis redis-cli --no-auth-warning -a roastrush_redis_2026 KEYS "*flash*"
   docker exec -it roastrush-redis redis-cli --no-auth-warning -a roastrush_redis_2026 DEL "flashsale:stock:fs-item-01"
   ```
3. Gọi API `POST /api/v1/flash-sales/reserve` (hoặc bấm **Săn ngay** trên UI).
4. **Cách đánh giá & xử lý:**
   - Nếu DB còn hàng mà API trả `409 FLASH_SALE_SOLD_OUT` (như `BUG-019` đã phát hiện) -> nghĩa là thiếu cơ chế tự warmup lại từ DB khi Redis miss key! Cần log bug và lưu log terminal + kết quả SQL làm bằng chứng.

---

## 2. Test ngắt Kafka -> Outbox lưu sự kiện -> Bật lại Kafka (`FLASH-021`, `REL-004`)
1. **Dừng Kafka:**
   ```powershell
   docker compose stop kafka
   ```
2. **Tạo đơn & thanh toán:** Tạo 1 đơn hàng mới và gửi VietQR webhook (`POST /api/v1/payments/vietqr-webhook`).
3. **Kiểm tra bảng Outbox trong MySQL:**
   ```powershell
   docker exec -it roastrush-mysql mysql -uroot -proastrush_root_2026 roast_rush_db -e "SELECT id, order_code, status, attempts, last_error FROM settlement_outbox ORDER BY created_at DESC LIMIT 5;"
   ```
   - Quan sát xem API webhook có bị treo/timeout do gọi Kafka đồng bộ không (`BUG-020`), và bản ghi Outbox có được lưu an toàn không.
4. **Bật lại Kafka và chờ 20–30 giây:**
   ```powershell
   docker compose start kafka
   ```
5. Chạy lại câu `SELECT` trên và kiểm tra Kafka UI (`http://localhost:8090` -> topic `roastrush.order.events`): Outbox phải chuyển sang `DELIVERED` và đơn hàng chuyển `PAID`.

---

## 3. Test Kafka Consumer gặp Poison Pill & Dead-Letter Queue (`REL-005`)
1. Mở **Kafka UI** (`http://localhost:8090`) -> chọn topic `roastrush.order.events` -> bấm **Produce Message** (hoặc dùng CLI):
   ```powershell
   echo '{"eventId":"bad-1","eventType":"ORDER_PAID","orderCode":"RR-INVALID-999"}' | docker exec -i roastrush-kafka /opt/bitnami/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic roastrush.order.events
   ```
2. Xem log của `order-service`:
   ```powershell
   docker compose logs -f --tail=50 order-service
   ```
3. Kiểm tra xem message lỗi có đi qua `roastrush.order.events-retry-2000/4000/8000` rồi vào `roastrush.order.events-dlt` không. Nếu thấy `DefaultErrorHandler` báo `cannot process SerializationException directly` lặp vô hạn (`BUG-021`) -> Consumer bị kẹt Poison Pill!

---

## 4. Test Circuit Breaker khi Downstream bị sập (`PAY-024`)
1. Tắt tạm `order-service`: `docker compose stop order-service`
2. Gọi `POST http://localhost:18080/api/v1/payments/initiate` qua Postman, bấm giờ phản hồi.
3. **Kỳ vọng:** Trả lỗi có kiểm soát (`409` hoặc `503`) trong dưới 1–2 giây, không treo vô hạn, không `500`.
4. **Nhớ bật lại ngay sau khi test xong:** `docker compose start order-service`

---

## 5. Test Flyway Migration khi khởi động lại service (`REL-008`)
1. Khởi động lại service: `docker compose restart product-service`
2. Kiểm tra log Flyway:
   ```powershell
   docker compose logs --tail=35 product-service | Select-String -Pattern "Flyway|Schema|migration"
   ```
3. **Kỳ vọng:** Log ghi `Schema roast_rush_db is up to date. No migration necessary.` và container lên `healthy` bình thường.

# Tasklist Nâng Cấp RoastRush Lên Chuẩn Website Cho Người Dùng Thật (Production)

Tài liệu này tổng hợp chi tiết các hạng mục còn thiếu logic, lỗ hổng bảo mật và phần còn dùng `mockData` / chế độ `Simulation` trên **3 luồng cốt lõi**: **Đăng ký/Đăng nhập**, **Thanh toán/Đặt hàng** và **Admin Dashboard**.

**Cách sử dụng tài liệu khi vừa học vừa build:**
- Làm xong mục nào thì đổi `- [ ]` thành `- [x]` để theo dõi tiến độ.
- Mỗi Task được thiết kế vừa gọn **1 commit sạch**, đi kèm **Tên Commit tiếng Việt gợi ý** theo chuẩn Conventional Commits (`feat(...)`, `fix(...)`, `security(...)`, `refactor(...)`).
- Trước khi commit bằng PowerShell, nhớ bật UTF-8 để giữ nguyên dấu tiếng Việt:
  ```powershell
  [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
  ```

---

## Bảng Tiến Độ Tổng Quan (12 Đợt — 29 Commit)

| Đợt | Task | Nội dung chính | Trạng thái | Tên Commit Tiếng Việt Gợi Ý |
| :---: | :---: | :--- | :---: | :--- |
| **1** | **1.1** | Bật RBAC tại Gateway & khóa `/admin/**`, `/internal/**` ở từng Microservice | `[x]` | `security(backend): bật phân quyền rbac admin tại gateway và bảo vệ api nội bộ giữa các service` |
| **1** | **1.2** | Route Guard trang Admin FE, API `settings/public` & tách luồng tải Customer/Admin | `[x]` | `feat(frontend): chặn truy cập trang admin theo quyền và tách luồng gọi api khách hàng với quản trị` |
| **1** | **1.3** | Gỡ toàn bộ MockData, nút 1-Click Admin, Simulation fallback & xử lý lỗi API thật | `[x]` | `refactor(frontend): gỡ toàn bộ dữ liệu mẫu mô phỏng và xử lý lỗi api thực tế trên cửa hàng với admin` |
| **2** | **2.1** | Server tự tính giá/voucher/ship, sửa trùng đơn Flash Sale & trừ/hoàn kho sản phẩm thường | `[x]` | `fix(order-service): tính tiền tại server, chống tạo trùng đơn flash sale và kiểm soát tồn kho thực` |
| **2** | **2.2** | Không trả chữ ký HMAC về FE, đối chiếu `amountVnd` ở Webhook & bật/tắt cổng thanh toán | `[x]` | `security(payment-service): khóa luồng webhook thanh toán phía server và đối chiếu số tiền đơn hàng` |
| **2** | **2.3** | Thay QR tĩnh bằng cổng Sandbox/VietQR thật, FE polling đơn & Retry/Outbox settlement | `[x]` | `feat(payment): tích hợp luồng thanh toán cổng thật và đồng bộ trạng thái đơn hàng tự động` |
| **3** | **3.1** | Access + Refresh Token rotation, thu hồi token khi Logout/Khóa user & Axios `401` | `[x]` | `feat(auth): bổ sung refresh token, thu hồi phiên khi đăng xuất và tự động xử lý hết hạn 401` |
| **3** | **3.2** | Đổi mật khẩu, Quên mật khẩu qua Email OTP, validate SĐT VN & chặn submit 2 lần | `[x]` | `feat(auth): xây dựng chức năng đổi mật khẩu, quên mật khẩu qua email và chuẩn hóa validate biểu mẫu` |
| **3** | **3.3** | Tách `DataSeeder` theo `@Profile("dev")`, bootstrap 1 Admin env & Rate Limit đăng nhập | `[x]` | `security(auth-service): tách dữ liệu seed theo môi trường và giới hạn tần suất đăng nhập` |
| **4** | **4.1** | Server-side Pagination/Filter/Sort ở Admin & nối bảng giữ chỗ Flash Sale thời gian thực | `[x]` | `feat(admin): chuyển phân trang tìm kiếm sang phía server và kết nối dữ liệu giữ chỗ thời gian thực` |
| **4** | **4.2** | Upload ảnh sản phẩm thật, quản lý nhiều SKU (250g/500g/1kg) & vòng đời Flash Sale | `[x]` | `feat(admin-catalog): bổ sung tải ảnh sản phẩm, quản lý biến thể sku và lịch chạy chiến dịch flash sale` |
| **4** | **4.3** | Quy trình Hoàn tiền (Refund), đối soát giao dịch lỗi & Nhật ký thao tác Admin (Audit Log) | `[x]` | `feat(admin-ops): bổ sung quy trình hoàn tiền thanh toán và nhật ký lịch sử thao tác quản trị` |
| **5** | **5.1** | Lưu Đánh giá (Reviews), Yêu thích (Wishlist) & Newsletter vào Database thật | `[x]` | `feat(engagement): lưu trữ đánh giá sản phẩm, yêu thích và bản tin vào database` |
| **5** | **5.2** | Lưu Giỏ hàng theo tài khoản DB, đồng bộ Multi-SKU & lọc giá trên Storefront | `[x]` | `feat(storefront): lưu giỏ hàng bền vững và đồng bộ đa biến thể sku thật` |
| **5** | **5.3** | Gửi Email thật (SMTP/MailHog) cho OTP Quên mật khẩu & thông báo đơn hàng | `[x]` | `feat(mail): tích hợp gửi email smtp thật cho otp quên mật khẩu và đơn hàng` |
| **6** | **6.1** | Thanh toán COD, ký VNPay HMAC v2.1.0 & Webhook biến động chuyển khoản VietQR | `[x]` | `feat(payment-real): bổ sung thanh toán cod, vnpay chuẩn v2.1.0 và webhook vietqr` |
| **6** | **6.2** | Sổ địa chỉ giao hàng nhiều địa chỉ & Tra cứu đơn bằng Mã đơn + SĐT | `[x]` | `feat(checkout-crm): xây dựng sổ địa chỉ khách hàng và tra cứu đơn công khai` |
| **7** | **7.1** | Nâng cấp Voucher (giới hạn lượt dùng, hạn sử dụng, mức giảm tối đa) | `[x]` | `feat(voucher): bổ sung hạn sử dụng, lượt dùng tối đa và quản lý bật tắt voucher` |
| **7** | **7.2** | Xuất CSV phía Server, Thông báo Admin thật, Retry Outbox & Duyệt đánh giá | `[x]` | `feat(admin-tools): bổ sung xuất csv server, thông báo admin thật và kiểm duyệt` |
| **8** | **8.1** | Xóa hẳn `mockData.ts`, Code-splitting Admin, trang 404 & Error Boundary | `[x]` | `refactor(frontend-prod): xóa bỏ mockdata, tối ưu bundle và hoàn thiện xử lý lỗi` |
| **8** | **8.2** | Docker volume lưu ảnh bền vững, kích hoạt Flyway prod & cấu hình CORS env | `[x]` | `chore(infra): cấu hình volume lưu ảnh, kích hoạt flyway và cors cho production` |
| **9** | **9.1** | Event-Driven với Kafka / Redpanda, Outbox Relay & Dead-Letter Queue (DLQ) | `[x]` | `feat(messaging): chuyển xử lý thanh toán và gửi email sang kafka event-driven` |
| **9** | **9.2** | Resilience4j Circuit Breaker, Redis Rate Limiter tại Gateway & Cache Catalog | `[x]` | `feat(resilience): thêm circuit breaker, rate limit phân tán và cache danh mục redis` |
| **10** | **10.1** | Lưu trữ ảnh trên Cloud Object Storage (MinIO / S3 / R2) thay Local Disk | `[x]` | `feat(storage): chuyển tải ảnh sản phẩm sang object storage chuẩn s3` |
| **10** | **10.2** | Tách 4 DB độc lập, tối ưu Index, quản lý Active Sessions & Security Headers | `[x]` | `security(hardening): tách database độc lập, active sessions và siết bảo mật production` |
| **11** | **11.1** | Distributed Tracing (Micrometer Brave) & Log JSON tập trung (`LogstashEncoder`) | `[x]` | `feat(observability): tích hợp micrometer tracing, lan truyền x-trace-id và log json logback` |
| **11** | **11.2** | Metrics Prometheus, Dashboard Grafana & Alerting sự cố | `[x]` | `feat(monitoring): cấu hình prometheus metrics, cảnh báo sự cố và dashboard grafana` |
| **12** | **12.1** | Smoke Test MySQL 8 + Redis 7 thật, k6 Load Test Flash Sale & Playwright E2E | `[x]` | `test(e2e-load): bổ sung kịch bản tải cao k6 flash sale, playwright e2e và smoke test mysql-redis` |
| **12** | **12.2** | Reverse Proxy HTTPS Caddy, Graceful Shutdown, vá lỗ hổng Docker & Backup/DR | `[x]` | `chore(deploy): cấu hình graceful shutdown, caddy https, vá lỗ hổng dockerfile và script backup-dr` |

---

## Đợt 1 — Khóa Bảo Mật RBAC & Gỡ Toàn Bộ Mock/Simulation (Ưu tiên cao nhất)

### - [x] Task 1.1: Bật phân quyền RBAC tại `api-gateway` và bảo vệ toàn bộ Microservices Backend

- **Phạm vi file liên quan:**
  - `service/api-gateway/src/main/resources/application.yml`
  - `service/api-gateway/src/main/java/com/roastrush/gateway/filter/JwtGatewayGlobalFilter.java`
  - `service/common-lib/src/main/java/com/roastrush/common/security/RoleHeaderAuthenticationFilter.java`
  - `service/common-lib/src/main/java/com/roastrush/common/security/InternalServiceAuthFilter.java`
  - `service/common-lib/src/main/java/com/roastrush/common/security/JsonSecurityHandlers.java`
  - `service/auth-service/src/main/java/com/roastrush/auth/infrastructure/security/SecurityConfig.java`
  - `service/product-service/src/main/java/com/roastrush/product/infrastructure/security/ServiceSecurityConfig.java`
  - `service/order-service/src/main/java/com/roastrush/order/infrastructure/security/ServiceSecurityConfig.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/infrastructure/security/ServiceSecurityConfig.java`
- **Checklist triển khai chi tiết:**
  - [x] Đổi `app.gateway.enforce-admin-rbac` trong `service/api-gateway/src/main/resources/application.yml` từ `false` sang `true` (hoặc cấu hình biến môi trường mặc định `true`).
  - [x] Tại `JwtGatewayGlobalFilter.java`, chặn trả `401 Unauthorized` nếu token sai/hết hạn khi truy cập các route yêu cầu đăng nhập (`/api/v1/users/**`, `/api/v1/orders/my`, `/api/v1/admin/**`), và trả `403 Forbidden` nếu không phải `ADMIN` gọi `/api/v1/admin/**`.
  - [x] Chặn tuyệt đối các request từ bên ngoài gọi thẳng vào `/api/v1/internal/**` qua `api-gateway` (trả `403 Forbidden`).
  - [x] Gắn `RoleHeaderAuthenticationFilter` (từ `common-lib`) vào `ServiceSecurityConfig.java` của cả 3 service (`product-service`, `order-service`, `payment-service`) thay cho `.anyRequest().permitAll()` hiện tại; yêu cầu `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")`.
  - [x] Tại `auth-service/SecurityConfig.java`, bỏ `/api/v1/admin/customers/**` khỏi danh sách `.permitAll()` và yêu cầu `hasRole("ADMIN")`.
  - [x] Bảo vệ `/api/v1/internal/**` ở `auth-service`, `order-service`, `product-service` bằng header bí mật nội bộ `X-Internal-Secret` lấy từ biến môi trường (`.env`).
  - [x] Cập nhật/bổ sung Integration Test xác minh user `CUSTOMER` gọi `/api/v1/admin/**` bị trả về `403`, còn `ADMIN` được phép `200`.
- **Cách kiểm chứng (Definition of Done):**
  - Chạy `mvn -B test` trong `service/` toàn bộ test pass.
  - Gọi `GET /api/v1/admin/orders` không token hoặc dùng JWT của `CUSTOMER` đều nhận HTTP `401`/`403`; dùng JWT `ADMIN` nhận `200`.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "security(backend): bật phân quyền rbac admin tại gateway và bảo vệ api nội bộ giữa các service"
  ```

---

### - [x] Task 1.2: Bảo vệ Route Admin ở Frontend & Tách luồng gọi API Public / Customer / Admin

- **Phạm vi file liên quan:**
  - `frontend/src/App.tsx`
  - `frontend/src/features/admin/AdminDashboardPage.tsx`
  - `frontend/src/features/admin/api/admin.api.ts`
  - `frontend/src/context/RoastRushContext.tsx`
  - `frontend/src/features/orders/OrdersPage.tsx`
  - `service/payment-service/src/main/java/com/roastrush/payment/interfaces/rest/PaymentController.java`
  - `service/api-gateway/src/main/resources/application.yml`
- **Checklist triển khai chi tiết:**
  - [x] Tạo endpoint công khai `GET /api/v1/settings/public` tại `PaymentController.java` (mở route tại `api-gateway` và `ServiceSecurityConfig`), chỉ trả về các trường an toàn cho khách mua hàng (`freeShippingThresholdVnd`, `reservationTtlMinutes`, `vnpayEnabled`, `momoEnabled`) — không lộ cấu hình HMAC nội bộ.
  - [x] Tại `App.tsx` và `AdminDashboardPage.tsx`, thêm Route Guard: nếu `activePage === 'ADMIN_DASHBOARD'` mà `!currentUser` thì chuyển sang `LOGIN`; nếu `currentUser.role !== 'ADMIN'` thì hiện thông báo từ chối truy cập và chuyển về `HOME`.
  - [x] Sửa `AdminDashboardPage.tsx` kiểm tra quyền trước khi gọi `handleSyncData()`.
  - [x] Tách hàm `refreshCustomersFromBackend()` trong `RoastRushContext.tsx` thành 3 hàm rõ ràng:
    - `loadPublicStorefrontData()`: gọi `/products`, `/flash-sales/active`, `/vouchers`, `/settings/public` (chạy cho mọi khách).
    - `loadCustomerOrdersData()`: chỉ gọi `/orders/my` khi đã đăng nhập (`currentUser !== null`).
    - `loadAdminDashboardData()`: chỉ gọi `/admin/customers`, `/admin/orders`, `/admin/payments/transactions`, `/admin/settings` khi `currentUser?.role === 'ADMIN'`.
  - [x] Cập nhật `OrdersPage.tsx` và `RoastRushContext.tsx` để khách hàng chỉ thấy danh sách đơn hàng của chính mình (`GET /api/v1/orders/my`), không bị rò rỉ toàn bộ đơn hệ thống từ `/admin/orders`.
- **Cách kiểm chứng (Definition of Done):**
  - Khi chưa đăng nhập hoặc đăng nhập bằng tài khoản `CUSTOMER`, mở Network Tab không thấy bất kỳ request `/api/v1/admin/**` nào được gửi đi.
  - Gõ thẳng URL `/admin` trên trình duyệt khi chưa là `ADMIN` sẽ bị chặn và điều hướng về Login/Home.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(frontend): chặn truy cập trang admin theo quyền và tách luồng gọi api khách hàng với quản trị"
  ```

---

### - [x] Task 1.3: Gỡ toàn bộ MockData, 1-Click Admin, Simulation Fallback & Xử lý lỗi API thật

- **Phạm vi file liên quan:**
  - `frontend/src/features/auth/LoginPage.tsx`
  - `frontend/src/context/RoastRushContext.tsx`
  - `frontend/src/features/admin/tabs/AdminFlashSaleTab.tsx`
  - `frontend/src/features/admin/tabs/AdminOverviewTab.tsx`
  - `frontend/src/features/admin/tabs/AdminSettingsTab.tsx`
  - `frontend/src/components/layout/admin/AdminHeader.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Tại `LoginPage.tsx`: xóa email/password điền sẵn (`minhquan@roastrush.vn` / `12345678`), và gỡ bỏ hoàn toàn khối nút `"Đăng nhập nhanh với quyền Quản trị viên (1-Click Access)"` chứa mật khẩu `admin123456`.
  - [x] Tại `RoastRushContext.tsx`:
    - Xóa nhánh Offline/Simulation fallback trong `loginUser()` và `registerUser()` (`mock-jwt-...`, tự cấp quyền `ADMIN` nếu email chứa `"admin"`). Nếu API lỗi hoặc mất mạng -> hiện toast lỗi rõ ràng và không tạo phiên đăng nhập giả.
    - Xóa nhánh tạo đơn `OrderStatus.PAID` & `PaymentStatus.SUCCESS` giả trong `processIdempotentPayment()` khi Backend gặp lỗi.
    - Bỏ khởi tạo state mặc định từ `INITIAL_DEMO_ORDERS`, `INITIAL_DEMO_TRANSACTIONS`, `INITIAL_CUSTOMERS`, `INITIAL_FLASH_SALE_CAMPAIGN`, `AVAILABLE_VOUCHERS`, `SPECIALTY_PRODUCTS` (khởi tạo mảng rỗng `[]` + trạng thái `isLoading` rõ ràng), và bỏ điều kiện `.length > 0` khi gán dữ liệu từ API (nếu DB trả `[]` phải cập nhật state thành `[]`).
    - Xóa toàn bộ `void adminApi...().catch(() => {})` ở các thao tác Admin (`updateProductStock`, `updateProductPriceAndStatus`, `updateFullProduct`, `createNewProduct`, `updateFlashSaleStock`, `updateFlashSaleItemConfig`, `createNewFlashSaleItem`, `warmupFlashSaleRedis`, `updateOrderStatus`, `bulkUpdateOrderStatus`, `createVoucher`, `deleteVoucher`, `updateSystemSettings`, `cancelOrderByCustomer`) — chuyển sang `async/await`, chỉ cập nhật state + hiện toast `"Thành công"` khi API trả `success === true`, nếu lỗi phải thông báo đúng message lỗi từ server.
  - [x] Tại `AdminFlashSaleTab.tsx`: xóa mảng cứng `DEMO_HISTORY_RESERVATIONS` (`res-hist-901`, `res-hist-902`).
  - [x] Tại `AdminOverviewTab.tsx`: bỏ fallback số liệu biểu đồ giả `REVENUE_BY_RANGE`; nếu API analytics lỗi hoặc chưa có đơn thì hiển thị biểu đồ `0đ` kèm trạng thái Empty/Retry rõ ràng.
  - [x] Tại `AdminSettingsTab.tsx`: gỡ bỏ nút `"Khôi phục dữ liệu Demo"` (`resetAdminDemoData`) khỏi giao diện vận hành thật.
  - [x] Tại `AdminHeader.tsx`: thay badge `Simulation` bằng trạng thái kết nối máy chủ thật (`Online` / `Mất kết nối API`).
- **Cách kiểm chứng (Definition of Done):**
  - Tắt Backend thử đăng nhập, đặt hàng hoặc sửa sản phẩm -> FE báo lỗi kết nối máy chủ, tuyệt đối không tự vào trang hay báo thành công giả.
  - Khi DB mới tinh chưa có đơn hàng, `AdminOverviewTab`, `AdminOrdersTab`, `AdminPaymentsTab` hiển thị `0` / trạng thái rỗng sạch sẽ.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "refactor(frontend): gỡ toàn bộ dữ liệu mẫu mô phỏng và xử lý lỗi api thực tế trên cửa hàng với admin"
  ```

---

## Đợt 2 — Chuẩn Hóa Tính Toàn Vẹn Đơn Hàng & Thanh Toán Thật

### - [x] Task 2.1: Server tự tính tiền, chống tạo trùng đơn Flash Sale & đồng bộ tồn kho sản phẩm thường

- **Phạm vi file liên quan:**
  - `service/order-service/src/main/java/com/roastrush/order/application/service/OrderReservationService.java`
  - `service/order-service/src/main/java/com/roastrush/order/application/dto/CreateReservationOrderRequest.java`
  - `service/order-service/src/main/java/com/roastrush/order/application/dto/UpdateOrderCheckoutRequest.java`
  - `service/order-service/src/main/java/com/roastrush/order/infrastructure/client/ProductServiceClient.java`
  - `service/order-service/src/main/java/com/roastrush/order/interfaces/rest/OrderReservationController.java`
  - `service/product-service/src/main/java/com/roastrush/product/interfaces/rest/ProductCatalogController.java`
  - `service/product-service/src/main/java/com/roastrush/product/application/service/ProductFlashSaleService.java`
  - `frontend/src/context/RoastRushContext.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Chuyển toàn bộ tính toán tiền về phía Server (`OrderReservationService.java`): FE chỉ gửi `{ items: [{ skuId, quantity, grindOption, weightGrams, flashSaleItemId }], voucherCode, shippingAddress }`; Server gọi `product-service` lấy giá SKU / giá Flash Sale, validate `voucherCode`, đọc ngưỡng freeship từ `SystemSettings` và tự tính `subtotalAmountVnd`, `shippingFeeVnd`, `discountAmountVnd`, `totalPayableVnd`. Không nhận giá từ client.
  - [x] Sửa lỗi tạo trùng 2 đơn hàng & trừ kho Flash Sale 2 lần:
    - Tách rõ 2 bước: Bước 1 (`rushFlashSaleItem`) tạo **1** đơn nháp `PENDING_PAYMENT` + giữ chỗ Redis duy nhất (không gọi `reserveFlashSaleApi` ở FE rồi gọi lại ở `OrderReservationService` gây trừ 2 lần).
    - Bước 2 ở Checkout (`PUT /api/v1/orders/{orderCode}/checkout-details`): cập nhật địa chỉ giao hàng, voucher, phương thức thanh toán vào đúng đơn đang giữ chỗ nếu có `activeReservation.orderCode`, chỉ tạo đơn mới nếu giỏ chỉ gồm sản phẩm thường chưa có reservation.
  - [x] Bổ sung trừ tồn kho (`availableStock` cập nhật atomic) cho sản phẩm thường tại `product-service` khi đặt đơn và tự động hoàn kho khi đơn bị hủy (`cancel`) hoặc hết hạn giữ chỗ (`expire`).
  - [x] Kiểm tra quyền chủ sở hữu trong `POST /api/v1/orders/{orderCode}/cancel` và `POST /api/v1/reservations/{id}/cancel`: so sánh `order.getUserId()` với `X-User-Id` (trừ khi caller là `ADMIN`), và chỉ cho hủy khi đơn ở trạng thái `PENDING_PAYMENT` / `PAID` (trước khi giao).
- **Cách kiểm chứng (Definition of Done):**
  - Thử chỉnh payload JSON ở DevTools đổi `totalPayableVnd = 1000` -> đơn hàng tạo ra vẫn tính đúng nguyên giá từ DB.
  - Mua 1 túi Flash Sale rồi thanh toán -> DB chỉ sinh đúng 1 đơn hàng và tồn kho Redis/DB chỉ giảm đúng 1 suất.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "fix(order-service): tính tiền tại server, chống tạo trùng đơn flash sale và kiểm soát tồn kho thực"
  ```

---

### - [x] Task 2.2: Khóa luồng Webhook Thanh toán phía Server & Đối chiếu số tiền đơn hàng

- **Phạm vi file liên quan:**
  - `service/payment-service/src/main/java/com/roastrush/payment/application/service/PaymentWebhookService.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/application/dto/InitiatePaymentResponse.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/infrastructure/client/DownstreamSettlementClient.java`
  - `service/payment-service/src/main/resources/application.yml`
  - `frontend/src/features/admin/api/admin.api.ts`
  - `frontend/src/features/checkout/CheckoutSection.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Xóa trường `signature` khỏi `InitiatePaymentResponse.java` và ngừng tính/trả chữ ký webhook HMAC về trình duyệt trong `PaymentWebhookService.initiatePayment()`.
  - [x] Gỡ bỏ `submitPaymentWebhookApi` khỏi Frontend (`admin.api.ts` và `RoastRushContext.tsx`): trình duyệt không bao giờ tự gọi `POST /api/v1/payments/webhook`.
  - [x] Kiểm tra `SystemSettings`: nếu `vnpayEnabled == false` hoặc `momoEnabled == false` thì cả `CheckoutSection.tsx` (ẩn/khóa nút chọn) và `PaymentWebhookService.initiatePayment()` (throw lỗi nghiệp vụ) đều chặn không cho thanh toán bằng cổng đang tắt.
  - [x] Trong `PaymentWebhookService.initiatePayment()` và `processWebhook()`: gọi sang `order-service` lấy thông tin đơn hàng để kiểm tra:
    - Đơn hàng tồn tại và đang ở trạng thái `PENDING_PAYMENT` (từ chối nếu đã `EXPIRED`, `CANCELLED` hoặc `PAID`).
    - `request.getAmountVnd() == order.getTotalPayableVnd()` (chặn thanh toán thiếu tiền).
  - [x] Chuẩn hóa cấu hình `INTERSERVICE_ENABLED=true` trong `.env.example` / `docker-compose.yml` cho môi trường chạy thật (`order-service` <-> `product-service`, `payment-service` <-> `order-service` & `auth-service`).
- **Cách kiểm chứng (Definition of Done):**
  - Response của `POST /api/v1/payments/initiate` không chứa HMAC signature của webhook.
  - Gửi webhook giả mạo sai `signature` hoặc sai `amountVnd` bị từ chối HTTP `400`/`403`.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "security(payment-service): khóa luồng webhook thanh toán phía server và đối chiếu số tiền đơn hàng"
  ```

---

### - [x] Task 2.3: Tích hợp cổng thanh toán Sandbox/VietQR thật & Đồng bộ trạng thái đơn tự động

- **Phạm vi file liên quan:**
  - `service/payment-service/src/main/java/com/roastrush/payment/application/service/PaymentWebhookService.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/interfaces/rest/PaymentController.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/infrastructure/client/DownstreamSettlementClient.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/domain/entity/SettlementOutboxEntity.java`
  - `frontend/src/features/checkout/CheckoutSection.tsx`
  - `frontend/src/context/RoastRushContext.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Tích hợp tạo URL thanh toán Sandbox chuẩn & VietQR động (`qrImageUrl`, `paymentUrl`, thông tin thụ hưởng) trong `PaymentWebhookService.initiatePayment()`, kèm cấu hình `returnUrl` qua biến môi trường.
  - [x] Thêm API cho Frontend kiểm tra trạng thái thanh toán của đơn (`GET /api/v1/payments/status/{orderCode}` và `GET /api/v1/orders/{orderCode}`).
  - [x] Tại `CheckoutSection.tsx`: xóa icon `<QrCode />` tĩnh và nút bấm giả `"Xác nhận đã thanh toán"`. Thay bằng:
    - Hiển thị VietQR động từ `qrImageUrl` & link mở cổng Sandbox (`paymentUrl`).
    - Tự động polling (mỗi 3 giây) trạng thái thanh toán từ Backend (`GET /payments/status/{orderCode}`); chỉ chuyển sang trang `ORDERS` & xóa giỏ hàng khi BE xác nhận `status === 'SUCCESS'`.
  - [x] Nâng cấp `DownstreamSettlementClient.java` & `PaymentWebhookService.java`: bổ sung bảng Outbox (`settlement_outbox`) + Scheduled Retry Job (`@Scheduled(fixedDelay = 15000)`) nếu `order-service` hoặc `auth-service` tạm thời lỗi mạng lúc webhook về, đảm bảo không xảy ra cảnh tiền đã thu (`SUCCESS`) mà đơn hàng vẫn treo `PENDING_PAYMENT`.
- **Cách kiểm chứng (Definition of Done):**
  - Đặt đơn qua Checkout -> redirect sang cổng thanh toán sandbox (hoặc hiện VietQR chứa đúng STK + số tiền + mã đơn); khi máy chủ nhận webhook hợp lệ thì trình duyệt tự động cập nhật sang `PAID` mà người dùng không thể tự bấm nút xác nhận.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(payment): tích hợp luồng thanh toán cổng thật và đồng bộ trạng thái đơn hàng tự động"
  ```

---

## Đợt 3 — Nâng Cấp Xác Thực & Quản Lý Tài Khoản Chuẩn Production

### - [x] Task 3.1: Bổ sung Access + Refresh Token, Thu hồi phiên khi Logout/Khóa user & Axios `401`

- **Phạm vi file liên quan:**
  - `service/auth-service/src/main/java/com/roastrush/auth/infrastructure/security/JwtTokenProvider.java`
  - `service/auth-service/src/main/java/com/roastrush/auth/application/service/AuthApplicationService.java`
  - `service/auth-service/src/main/java/com/roastrush/auth/interfaces/rest/AuthController.java`
  - `service/auth-service/src/main/resources/db/migration/` (thêm `V2__refresh_tokens.sql`)
  - `service/api-gateway/src/main/java/com/roastrush/gateway/filter/JwtGatewayGlobalFilter.java`
  - `frontend/src/lib/http/axiosClient.ts`
  - `frontend/src/features/auth/api/auth.api.ts`
  - `frontend/src/features/auth/LoginPage.tsx`
  - `frontend/src/context/RoastRushContext.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Rút ngắn thời hạn `accessToken` xuống `15 phút` (`900000 ms`) và sinh `refreshToken` (thời hạn 7 ngày hoặc 30 ngày nếu `rememberMe === true`) lưu trong bảng `refresh_tokens` / Redis (có cơ chế Refresh Token Rotation).
  - [x] Nối checkbox `rememberMe` ở `LoginPage.tsx` vào `loginUser()` và payload `/api/v1/auth/login`.
  - [x] Thêm endpoint `POST /api/v1/auth/refresh` và `POST /api/v1/auth/logout` (thu hồi `refreshToken` + đưa `jti` của `accessToken` vào Redis blacklist hoặc tăng `tokenVersion` trên `UserEntity`).
  - [x] Khi Admin đổi trạng thái user sang `LOCKED`, tự động thu hồi toàn bộ `refreshToken` và vô hiệu hóa phiên đang đăng nhập của user đó.
  - [x] Thêm Axios Response Interceptor trong `axiosClient.ts`: khi gặp `401 Unauthorized`, tự động gọi `/auth/refresh` một lần rồi retry request cũ; nếu refresh thất bại thì xóa token, dọn state và chuyển về `LOGIN`.
  - [x] Trong `logoutUser()` (`RoastRushContext.tsx`): gọi API `/auth/logout`, đồng thời dọn sạch `currentUser`, `orderHistory`, `customers`, `paymentTransactions`, `wishlistIds`, `activeReservation` khỏi state và `localStorage`.
- **Cách kiểm chứng (Definition of Done):**
  - Token hết hạn -> FE tự gia hạn thầm lặng không làm rớt thao tác; bấm Logout hoặc bị Admin khóa tài khoản -> token cũ gọi API bị từ chối `401`.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(auth): bổ sung refresh token, thu hồi phiên khi đăng xuất và tự động xử lý hết hạn 401"
  ```

---

### - [x] Task 3.2: Đổi mật khẩu, Quên mật khẩu qua Email & Chuẩn hóa Validate biểu mẫu

- **Phạm vi file liên quan:**
  - `service/auth-service/src/main/java/com/roastrush/auth/application/service/AuthApplicationService.java`
  - `service/auth-service/src/main/java/com/roastrush/auth/interfaces/rest/AuthController.java`
  - `service/auth-service/src/main/java/com/roastrush/auth/interfaces/rest/UserProfileController.java`
  - `frontend/src/features/auth/api/auth.api.ts`
  - `frontend/src/features/auth/LoginPage.tsx`
  - `frontend/src/features/auth/RegisterPage.tsx`
  - `frontend/src/features/auth/ProfilePage.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Thêm API `PUT /api/v1/users/password` (kiểm tra `currentPassword`, mã hóa BCrypt `newPassword`, bắt buộc khác mật khẩu cũ) và tạo form **"Đổi mật khẩu"** trong `ProfilePage.tsx`.
  - [x] Xây dựng luồng **"Quên mật khẩu"** thật (`POST /api/v1/auth/forgot-password` gửi OTP/link qua `spring-boot-starter-mail` + lưu TTL Redis/DB, và `POST /api/v1/auth/reset-password`) thay thế `alert(...)` trong `LoginPage.tsx`.
  - [x] Xóa địa chỉ cứng `DEFAULT_VN_ADDRESS` trong `AuthApplicationService.java` (lưu `""` hoặc giá trị user nhập khi đăng ký, yêu cầu nhập địa chỉ thật lúc Checkout).
  - [x] Đồng bộ quy tắc validate FE + BE: định dạng SĐT Việt Nam (`0[3|5|7|8|9]\d{8}`), độ dài & độ mạnh mật khẩu tối thiểu 8 ký tự (chữ + số).
  - [x] Thêm state `isSubmitting` / disable nút submit trên `LoginPage.tsx`, `RegisterPage.tsx`, `ProfilePage.tsx` để chống click liên tiếp 2 lần khi mạng chậm.
- **Cách kiểm chứng (Definition of Done):**
  - User đổi mật khẩu thành công và đăng nhập lại bằng mật khẩu mới; dùng Quên mật khẩu nhận OTP qua MailHog/SMTP sandbox và đặt lại mật khẩu thành công.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(auth): xây dựng chức năng đổi mật khẩu, quên mật khẩu qua email và chuẩn hóa validate biểu mẫu"
  ```

---

### - [x] Task 3.3: Tách DataSeeder theo môi trường & Giới hạn tần suất đăng nhập (Rate Limiting)

- **Phạm vi file liên quan:**
  - `service/auth-service/src/main/java/com/roastrush/auth/infrastructure/seed/AuthDataSeeder.java`
  - `service/product-service/src/main/java/com/roastrush/product/infrastructure/seed/ProductDataSeeder.java`
  - `service/order-service/src/main/java/com/roastrush/order/infrastructure/seed/OrderDataSeeder.java`
  - `service/api-gateway/src/main/resources/application.yml`
  - `.env.example`
- **Checklist triển khai chi tiết:**
  - [x] Tách `AuthDataSeeder.java` (12 khách hàng mẫu) và `OrderDataSeeder.java` (đơn mẫu) sang profile phát triển (`@Profile({"dev", "local"})`), không chạy trên môi trường `prod`.
  - [x] Tạo riêng `AdminBootstrapInitializer` chạy trên `prod`: chỉ khởi tạo **1 tài khoản Admin duy nhất** nếu DB chưa có Admin, đọc email & mật khẩu mạnh từ biến môi trường (`ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD` trong `.env.example`).
  - [x] Cấu hình Rate Limiting (Redis RateLimiter ở `api-gateway` hoặc Bucket4j trong `auth-service`) cho các endpoint nhạy cảm (`/api/v1/auth/login`, `/api/v1/auth/register`, `/api/v1/auth/forgot-password`) nhằm chống brute-force mật khẩu và spam OTP.
- **Cách kiểm chứng (Definition of Done):**
  - Khởi động với profile `prod`: DB không có 12 khách hàng giả hay đơn hàng mẫu; chỉ có duy nhất tài khoản Admin từ biến môi trường.
  - Gửi sai mật khẩu quá ngưỡng (ví dụ 5–10 lần/phút) bị trả về `429 Too Many Requests`.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "security(auth-service): tách dữ liệu seed theo môi trường và giới hạn tần suất đăng nhập"
  ```

---

## Đợt 4 — Nâng Cấp Admin Dashboard Cho Quy Mô Dữ Liệu Lớn & Vận Hành Thực Tế

### - [x] Task 4.1: Server-side Pagination / Filter / Sort & Dữ liệu Giữ chỗ Flash Sale thời gian thực

- **Phạm vi file liên quan:**
  - `service/order-service/src/main/java/com/roastrush/order/interfaces/rest/OrderReservationController.java`
  - `service/order-service/src/main/java/com/roastrush/order/application/service/OrderReservationService.java`
  - `service/product-service/src/main/java/com/roastrush/product/interfaces/rest/ProductCatalogController.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/interfaces/rest/PaymentController.java`
  - `frontend/src/features/admin/api/admin.api.ts`
  - `frontend/src/features/admin/tabs/AdminCustomersTab.tsx`
  - `frontend/src/features/admin/tabs/AdminOrdersTab.tsx`
  - `frontend/src/features/admin/tabs/AdminProductsTab.tsx`
  - `frontend/src/features/admin/tabs/AdminPaymentsTab.tsx`
  - `frontend/src/features/admin/tabs/AdminFlashSaleTab.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Bổ sung trả về `PageResponse<T>` có `page`, `size`, `keyword`, `status`/`tier`/`provider` filter & `sort` tại Backend cho `/admin/orders`, `/admin/products`, `/admin/payments/transactions` (đồng nhất với `/admin/customers` đã có).
  - [x] Cập nhật `AdminCustomersTab`, `AdminOrdersTab`, `AdminProductsTab`, `AdminPaymentsTab` gọi thẳng API phân trang/tìm kiếm phía Server khi Admin đổi trang, đổi `pageSize`, tìm kiếm (debounce) hoặc đổi bộ lọc — không tải toàn bộ bảng về `.slice()` ở trình duyệt.
  - [x] Nối bảng **"Phiên giữ chỗ Flash Sale"** trong `AdminFlashSaleTab.tsx` với API thật `GET /api/v1/admin/reservations/active`, nút **"Thu hồi giữ chỗ"** (`POST /admin/reservations/{id}/release`) và nút **"Quét phiên quá hạn"** (`POST /admin/reservations/sweep-expired`).
- **Cách kiểm chứng (Definition of Done):**
  - Seed thử 100+ bản ghi đơn hàng/khách hàng -> đổi trang ở Admin Dashboard gửi request `?page=1&size=10` và trả đúng 10 dòng, tổng số trang hiển thị chính xác.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(admin): chuyển phân trang tìm kiếm sang phía server và kết nối dữ liệu giữ chỗ thời gian thực"
  ```

---

### - [x] Task 4.2: Upload ảnh sản phẩm thật, Quản lý nhiều SKU & Vòng đời Chiến dịch Flash Sale

- **Phạm vi file liên quan:**
  - `service/product-service/src/main/java/com/roastrush/product/interfaces/rest/ProductCatalogController.java`
  - `service/product-service/src/main/java/com/roastrush/product/application/service/ProductFlashSaleService.java`
  - `service/product-service/src/main/java/com/roastrush/product/domain/entity/FlashSaleCampaignEntity.java` (nếu tách bảng chiến dịch)
  - `frontend/src/features/admin/tabs/AdminProductsTab.tsx`
  - `frontend/src/features/admin/tabs/AdminFlashSaleTab.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Xây dựng tính năng upload ảnh sản phẩm thật (tích hợp Cloudinary / S3 / MinIO hoặc endpoint upload multipart trên `product-service`) thay cho URL Unsplash gán cứng khi tạo/sửa sản phẩm trong `AdminProductsTab.tsx`.
  - [x] Cho phép Admin quản lý đầy đủ các biến thể SKU (túi 250g, 500g, 1kg; cỡ xay) và xóa mềm/ngừng kinh doanh sản phẩm thay vì chỉ chỉnh `p.skus[0]`.
  - [x] Bổ sung CRUD quản lý vòng đời chiến dịch Flash Sale tại `AdminFlashSaleTab.tsx`: tạo chiến dịch mới, chỉnh `startTime` / `endTime`, trạng thái `UPCOMING` / `ACTIVE` / `ENDED` và xóa/gỡ item khỏi chiến dịch.
- **Cách kiểm chứng (Definition of Done):**
  - Admin chọn file ảnh từ máy tính upload khi tạo sản phẩm mới -> ảnh hiển thị đúng trên Storefront Catalog và ProductDetailPage sau khi tải lại trang.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(admin-catalog): bổ sung tải ảnh sản phẩm, quản lý biến thể sku và lịch chạy chiến dịch flash sale"
  ```

---

### - [x] Task 4.3: Quy trình Hoàn tiền (Refund) & Nhật ký lịch sử thao tác quản trị (Audit Log)

- **Phạm vi file liên quan:**
  - `service/payment-service/src/main/java/com/roastrush/payment/application/service/PaymentWebhookService.java`
  - `service/payment-service/src/main/java/com/roastrush/payment/interfaces/rest/PaymentController.java`
  - `service/order-service/src/main/java/com/roastrush/order/domain/entity/AdminAuditLogEntity.java` (hoặc đặt tại `common-lib` / từng service)
  - `frontend/src/features/admin/tabs/AdminPaymentsTab.tsx`
  - `frontend/src/features/admin/AdminDashboardPage.tsx`
- **Checklist triển khai chi tiết:**
  - [x] Bổ sung trạng thái lọc giao dịch (`ALL`, `SUCCESS`, `PENDING`, `FAILED`, `REFUNDED`) và nút/API **Hoàn tiền (`POST /api/v1/admin/payments/{id}/refund`)** trong `AdminPaymentsTab.tsx` (kèm cập nhật đơn hàng sang `REFUNDED`/`CANCELLED` và hoàn tồn kho).
  - [x] Tạo bảng `admin_audit_logs` (lưu `actorId`, `actorEmail`, `action`, `targetType`, `targetId`, `beforeValue`, `afterValue`, `createdAt`) ghi lại mọi thao tác nhạy cảm: sửa giá/tồn kho, đổi trạng thái đơn hàng, khóa/nâng hạng khách hàng, thay đổi `SystemSettings`, hoàn tiền.
  - [x] Bổ sung màn hình hoặc drawer **"Nhật ký thao tác"** trên Admin Dashboard để kiểm tra lịch sử vận hành.
- **Cách kiểm chứng (Definition of Done):**
  - Thực hiện đổi giá 1 sản phẩm hoặc hoàn tiền 1 đơn -> bản ghi Audit Log tương ứng xuất hiện đầy đủ thông tin người thực hiện và thời gian.
- **Tên Commit tiếng Việt gợi ý:**
  ```powershell
  git commit -m "feat(admin-ops): bổ sung quy trình hoàn tiền thanh toán và nhật ký lịch sử thao tác quản trị"
  ```

---

## Đợt 5 — Lưu Trữ DB Thật Cho Toàn Bộ Dữ Liệu Khách Hàng & Đồng Bộ Storefront

### - [x] Task 5.1: Lưu Đánh giá (Reviews), Yêu thích (Wishlist) & Newsletter vào Database thật

- **Checklist triển khai chi tiết:**
  - [x] Tạo bảng `product_reviews` & `newsletter_subscribers` trên `product-service` cùng API đọc/gửi đánh giá, kiểm duyệt xóa đánh giá và đăng ký nhận bản tin.
  - [x] Tạo bảng `user_wishlists` trên `auth-service` cùng API `GET/POST/DELETE /api/v1/users/wishlist` theo tài khoản đăng nhập.
  - [x] Nối `ProductDetailPage.tsx`, `RoastRushContext.tsx` và `HomeSection.tsx` dùng API thật thay cho `localStorage` & state tạm.

---

### - [x] Task 5.2: Giỏ hàng bền vững trên DB & Đồng bộ Multi-SKU thật trên Storefront

- **Checklist triển khai chi tiết:**
  - [x] Tạo bảng `user_cart_items` trên `order-service` cùng API `GET/PUT/DELETE /api/v1/cart` (định tuyến qua Gateway kèm kiểm tra JWT).
  - [x] Tự động khôi phục & gộp giỏ hàng giữa các thiết bị khi user đăng nhập trong `RoastRushContext.tsx`.
  - [x] Cập nhật `ProductDetailPage.tsx` và `CatalogSection.tsx`: chọn đúng biến thể SKU thật từ DB, khóa mua khi hết hàng, bổ sung lọc giá/còn hàng và phân trang Catalog.

---

### - [x] Task 5.3: Gửi Email thật (SMTP / MailHog) cho OTP Quên mật khẩu & Thông báo đơn hàng

- **Checklist triển khai chi tiết:**
  - [x] Tích hợp `spring-boot-starter-mail` trong `auth-service` và thêm container `mailhog` vào `docker-compose.yml`.
  - [x] Tạo `EmailNotificationService` gửi email HTML chứa mã OTP 6 số khi Quên mật khẩu và gửi email xác nhận đơn hàng `PAID` / hoàn tiền `REFUNDED`.

---

## Đợt 6 — Hoàn Thiện Thanh Toán, Địa Chỉ & Tra Cứu Đơn Hàng Thực Tế

### - [x] Task 6.1: Tích hợp Thanh toán COD, Chuẩn hóa VNPay v2.1.0 & Webhook VietQR
- [x] Bổ sung `payment_method` trên `orders`, xác nhận đơn COD (`confirmCodOrder` + email `COD_CONFIRMED`) và công tắc bật/tắt COD trong `system_settings` & `AdminSettingsTab.tsx`.
- [x] Chuẩn hóa URL thanh toán VNPay v2.1.0 (`VnPayGatewayHelper`) ký HMAC-SHA512 cùng endpoint `GET /api/v1/payments/vnpay-ipn` và `GET /api/v1/payments/vnpay-return`.
- [x] Bổ sung Webhook nhận biến động chuyển khoản VietQR (`POST /api/v1/payments/vietqr-webhook` chuẩn SePay/Casso, tự tách mã đơn `RR-XXXXXX`, đối chiếu số tiền và kích hoạt Outbox).

### - [x] Task 6.2: Sổ Địa Chỉ Giao Hàng & Tra Cứu Đơn Hàng Công Khai
- [x] Xây dựng bảng `user_addresses` cùng REST API CRUD `/api/v1/users/addresses` trong `auth-service` và giao diện quản lý Sổ địa chỉ trên `ProfilePage.tsx` + chọn nhanh khi `CheckoutSection.tsx`.
- [x] Bổ sung `GET /api/v1/orders/track` tra cứu đơn hàng công khai bằng Mã đơn + SĐT, xử lý kết quả trả về VNPay return URL và nút Mua lại (Reorder) trên `OrdersPage.tsx`.

---

## Đợt 7 — Hoàn Thiện Vận Hành Admin & Chính Sách Khuyến Mãi Nâng Cao

### - [x] Task 7.1: Nâng cấp Voucher (Giới hạn lượt dùng, Hạn sử dụng, Mức giảm tối đa)
- [x] Bổ sung `max_discount_vnd`, `usage_limit`, `used_count`, `starts_at`, `expires_at`, `active` trên DB (`product-service`), kiểm tra đầy đủ điều kiện hiệu lực khi validate/quote và tăng `used_count` tự động từ `order-service`.
- [x] Nâng cấp `AdminVouchersTab.tsx`: tạo/sửa Voucher đầy đủ giới hạn lượt dùng, lịch hiệu lực, thanh tiến độ lượt dùng và bật/tắt tức thời.

### - [x] Task 7.2: Công cụ Vận hành Admin (CSV Server, Thông báo thật, Retry Outbox, Duyệt Review)
- [x] Xuất CSV từ Backend theo bộ lọc (`GET /api/v1/admin/orders/export`, `GET /api/v1/admin/customers/export`) nối vào `AdminDashboardPage.tsx` và `AdminCustomersTab.tsx`.
- [x] Giám sát & thử gửi lại thủ công bảng `settlement_outbox` (`GET /api/v1/admin/payments/outbox`, `POST /api/v1/admin/payments/outbox/{id}/retry`) trên `AdminPaymentsTab.tsx`.
- [x] Tạo màn hình kiểm duyệt đánh giá sản phẩm & xem danh sách Newsletter (`AdminReviewsTab.tsx` + `/api/v1/admin/reviews`), và gắn chuông thông báo vận hành thật trên `AdminHeader.tsx`.

---

## Đợt 8 — Dọn Dẹp Tàn Dư Mock & Chuẩn Hóa Hạ Tầng Production

### - [x] Task 8.1: Xóa hẳn `mockData.ts`, Tách Bundle Admin & Trang Lỗi
- [x] Tách `formatVnd` sang `frontend/src/utils/format.ts`, cập nhật toàn bộ 17 import và xóa hẳn `frontend/src/data/mockData.ts`.
- [x] Lazy-load `AdminDashboardPage` bằng `React.lazy` + `Suspense`, bổ sung `ErrorBoundary.tsx` và trang `NotFoundPage.tsx` (route `/404` & fallback đường dẫn lạ).

### - [x] Task 8.2: Bền vững dữ liệu & Hạ tầng Deploy Production
- [x] Gắn named Docker volume `product_uploads_data` cho `/app/uploads/products`, cấu hình `CORS_ALLOWED_ORIGINS` động trên `api-gateway` và `auth-service`.
- [x] Tích hợp `flyway-core` + `flyway-mysql` và kích hoạt Flyway cho profile `mysql` với bảng lịch sử tách biệt cho từng microservice.

---

## Đợt 9 — Kiến trúc Bất đồng bộ (Event-Driven) & Chống Sập Dây Chuyền (Resilience)

### - [x] Task 9.1: Event-Driven với Kafka / Redpanda, Outbox Relay & Dead-Letter Queue (DLQ)
- [x] Phát sự kiện `order.paid`, `order.cod-confirmed`, `order.refunded`, `order.expired` từ bảng Outbox lên Kafka/Redpanda thay cho gọi HTTP đồng bộ giữa `payment-service`, `order-service` và `auth-service`.
- [x] Cài đặt Consumer idempotent kèm cơ chế Retry theo cấp số nhân và Dead-Letter Queue (DLQ) để không mất sự kiện cộng điểm thành viên hoặc gửi email.

### - [x] Task 9.2: Resilience4j, Distributed Rate Limiter tại Gateway & Redis Cache
- [x] Tích hợp Resilience4j (`CircuitBreaker`, `TimeLimiter`, `Bulkhead`) cho toàn bộ `RestClient` liên service.
- [x] Cấu hình **Redis Token-Bucket Rate Limiter** tại `api-gateway` cho `/api/v1/orders/reserve`, `/api/v1/flash-sales/**`, `/api/v1/auth/**` thay bộ đếm in-memory.
- [x] Thêm Redis Cache + Cache Invalidation cho danh mục sản phẩm (`GET /api/v1/products`) khi Admin thêm/sửa sản phẩm hoặc đổi tồn kho.

---

## Đợt 10 — Lưu Trữ Đám Mây (S3/MinIO), Tách DB Độc Lập & Bảo Mật Nâng Cao

### - [x] Task 10.1: Chuyển Upload Ảnh sang Object Storage (MinIO / AWS S3 / Cloudflare R2)
- [x] Thay lưu ảnh trên local disk bằng S3-compatible storage (`S3ObjectStorageClient` + MinIO service) để hỗ trợ scale nhiều instance `product-service`.
- [x] Kiểm tra magic bytes tệp ảnh (PNG/JPEG/GIF/WEBP) và giới hạn kích thước tải lên (`ProductImageStorageService`).

### - [x] Task 10.2: Tách 4 Database Độc Lập, Tối Ưu Index & Bảo Mật Tài Khoản
- [x] Tách 4 database/schema độc lập (`roastrush_auth_db`, `roastrush_product_db`, `roastrush_order_db`, `roastrush_payment_db` trong `infra/mysql/init-databases.sql`) và bổ sung composite index cho các truy vấn lọc/phân trang lớn (`auth/V5`, `product/V5`, `order/V5`, `payment/V4`).
- [x] Bổ sung theo dõi thiết bị/IP phiên đăng nhập & trang quản lý phiên (`Active Sessions` + thu hồi phiên từ xa) trên `ProfilePage.tsx` và `UserProfileController`.
- [x] Thêm HTTP Security Headers (`CSP`, `HSTS`, `X-Frame-Options`, `X-Content-Type-Options`) tại `SecurityHeadersGlobalFilter` / `nginx.conf` và ẩn dữ liệu nhạy cảm (`PiiMaskingUtil`) trong log.

---

## Đợt 11 — Quan Sát Hệ Thống (Observability: Tracing, Metrics, Logging & Cảnh báo)

### - [x] Task 11.1: Distributed Tracing (Micrometer Brave) & Log JSON Tập Trung
- [x] Tích hợp Micrometer Tracing (`micrometer-tracing-bridge-brave`) và truyền `X-Trace-Id` / `X-Correlation-Id` xuyên suốt từ `TraceCorrelationGatewayFilter` (`api-gateway`) qua `MdcCorrelationFilter` tại các microservice.
- [x] Chuẩn hóa định dạng JSON logging (`logstash-logback-encoder` qua `logback-spring.xml` cho profile `mysql`/`prod`) kèm `serviceName`, `traceId`, `spanId`, `idempotencyKey`.

### - [x] Task 11.2: Metrics Prometheus, Dashboard Grafana & Alerting
- [x] Mở endpoint `/actuator/prometheus` cho cả 5 service; cấu hình `prometheus.yml` và Dashboard Grafana (`roastrush-overview.json`) theo dõi RPS, độ trễ p95, lỗi 5xx, JVM Heap và HikariCP pool.
- [x] Cấu hình Alerting rules (`infra/observability/alerts.yml`) cho service down, tỷ lệ lỗi 5xx > 2%, p95 > 800ms và nghẽn HikariCP, chạy qua profile `observability` trong `docker-compose.yml`.

---

## Đợt 12 — Kiểm Thử Thực Chiến & Triển Khai Production Zero-Downtime

### - [x] Task 12.1: Smoke Test (MySQL 8 + Redis 7 thật), k6 Load Test & Playwright E2E
- [x] Bổ sung `ProductMysqlRedisRealInfraTest` (`@Tag("real-infra")`) và script `infra/scripts/run-real-infra-tests.sh` chạy trên container MySQL 8.0 + Redis 7.4 thật để xác minh Flyway migration, `@Version` Optimistic Locking và Lua Script Flash Sale.
- [x] Xây dựng kịch bản `k6/flashsale-stress-test.js` mô phỏng 500 VUs săn Flash Sale đồng thời + webhook trùng lặp (đảm bảo `0` lỗi 5xx / `0 oversell`).
- [x] Xây dựng bộ **Playwright E2E** (`frontend/playwright.config.ts`, `frontend/e2e/storefront-and-admin.spec.ts`, script `test:e2e`) kiểm tra tự động các luồng Storefront, Tra cứu đơn, Checkout và Admin Guard.

### - [x] Task 12.2: Deploy HTTPS Zero-Downtime, Vá Lỗ Hổng Docker & Backup/DR
- [x] Cấu hình Reverse Proxy Caddy (`infra/caddy/Caddyfile`) với SSL/HTTPS tự động, `server.shutdown: graceful` (`30s`), và health `liveness`/`readiness` probes cho cả 5 service.
- [x] Nâng cấp base image (`node:22-alpine`, `nginx:1.27-alpine`, `apk upgrade`) và bổ sung `HEALTHCHECK` + JVM container flags trong `service/Dockerfile` và `frontend/Dockerfile`.
- [x] Thiết lập script `infra/scripts/backup-mysql.sh` (dump 4 DB, nén `.sql.gz`, `.sha256`, tuỳ chọn đẩy S3/MinIO, xoay vòng 14 ngày) và `infra/scripts/restore-mysql.sh` (xác minh checksum + `--confirm`).

---

> [!NOTE]
> Các bug kiểm thử thủ công trong [priority_tasklist.md](file:///d:/Workspace/RoastRush/priority_tasklist.md) (mục 2.2–2.5) được giữ riêng để bạn tự ghi nhận vào Google Sheet / Excel khi test hệ thống.


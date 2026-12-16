# RoastRush — Tasklist Hoàn Thiện Tính Năng & Giao Diện Trước Khi Kiểm Thử

> Phân tách từ kết quả rà soát toàn bộ `frontend/src` và `service/`:
> - **Phần A (Build & Hoàn thiện ngay)**: Các lỗi sai hợp đồng FE–BE, gãy luồng chính, thiếu nút/form/chức năng và dữ liệu hardcode sai bản chất.
> - **Phần B (Chừa lại cho giai đoạn Kiểm thử QA)**: Các edge-case, validate biên, bảo mật nâng cao và tối ưu UX nhỏ để bạn tự kiểm thử và ghi nhận vào Google Sheet / Excel.

---

## Phần A — Các hạng mục Build & Hoàn thiện ngay

### A1. Hợp đồng Backend & Cấu hình cốt lõi
- [x] **A1.1** Sửa thụt lề `payment:` trong `service/payment-service/src/main/resources/application.yml` từ dưới `resilience4j:` ra thành `app.payment:` để service khởi động đúng ngoài profile `test`.
- [x] **A1.2** Đồng bộ tên JSON `isFlashSaleApplied` trên `CartItemDto` (`@JsonProperty("isFlashSaleApplied")`) để không bị mất cờ Flash Sale khi Jackson serialize thành `flashSaleApplied`.

### A2. Luồng Giỏ hàng, Giữ chỗ 15 phút, Checkout & Thanh toán
- [x] **A2.1** Sửa `addCatalogProductToCart` trong `RoastRushContext.tsx` không tạo `activeReservation` giả ở client (tránh lỗi `404 ORDER_NOT_FOUND` khi bấm thanh toán).
- [x] **A2.2** Sửa `manualReleaseReservation` gọi đúng endpoint khách hàng `POST /api/v1/reservations/{id}/cancel` thay vì API Admin `/admin/reservations/{id}/release`, tránh lỗi `401/403` và double-release.
- [x] **A2.3** Cấp `guestSessionId` riêng theo trình duyệt cho khách chưa đăng nhập khi săn Flash Sale; dọn/hủy giữ chỗ hợp lý và đồng bộ tăng/giảm/xóa item Flash Sale trong giỏ với BE.
- [x] **A2.4** Reset `currentIdempotencyKey` khi người dùng đổi phương thức thanh toán / thay đổi giỏ hàng; lưu `orderCode` ngay khi `createOrderReservationApi` thành công dù bước `initiatePaymentApi` sau đó lỗi.
- [x] **A2.5** Nối `applyVoucherCode` gọi `POST /api/v1/vouchers/validate` của BE thay vì chỉ kiểm tra mảng local.
- [x] **A2.6** Sửa `CheckoutSection.tsx`: chỉ hiển thị QR VietQR khi phương thức là `VIETQR` (không hiện QR khi chọn `VNPAY`/`MOMO`), thêm giới hạn/dừng polling khi `FAILED`/`REFUNDED` hoặc hết giờ giữ chỗ, sửa format `streetAddress` tránh trùng tên tỉnh hoặc gửi chuỗi `", <tỉnh>"` khi rỗng.
- [x] **A2.7** Sửa `OrdersPage.tsx`: tự động xóa giỏ hàng & `activeReservation` khi VNPay redirect về `/orders` thành công; thêm nút **"Thanh toán ngay"** cho đơn `PENDING_PAYMENT` và nút **"Đánh giá"** cho đơn `DELIVERED`; thêm empty state khi lọc đơn.

### A3. Auth, Profile & Storefront UI
- [x] **A3.1** Sửa `ProfilePage.tsx`: đồng bộ state form khi `currentUser` cập nhật từ `/auth/me`, xử lý `defaultAddress` hợp lệ với `@NotBlank` của BE, sửa lỗi double-logout race khi đổi mật khẩu (`axiosClient` bỏ qua refresh với `/auth/logout` và không gọi `/auth/logout` bằng token đã revoke), dọn `wishlistIds`/`cartItems`/`userFlashSaleQuota` khi đăng xuất.
- [x] **A3.2** Bổ sung trạng thái Loading / Error cho dữ liệu công khai trên Storefront (`HomeSection`, `CatalogSection`, `ProductDetailPage`, `FlashSaleSection`) tránh nháy `"0 sản phẩm"` / `"Không tìm thấy sản phẩm"` khi F5 trực tiếp `/products/:slug`.
- [x] **A3.3** Sửa `FlashSaleSection.tsx` đồng bộ lại đồng hồ đếm ngược theo `campaign.endTime` / `serverCurrentTime` từ BE và khóa nút mua khi chiến dịch không `ACTIVE` hoặc đang xử lý; đọc mốc freeship `systemSettings.freeShippingThresholdVnd` ở `Header.tsx` & `MiniCartDrawer.tsx` thay vì hardcode `500.000đ`.
- [x] **A3.4** Sửa `ProductDetailPage.tsx`: không hiển thị điểm sao mặc định `5.0 / 5.0` khi chưa có đánh giá và cho phép chọn đủ 1–5 sao khi viết review.

### A4. Admin Dashboard (Form, Trạng thái, Overview & Settings)
- [x] **A4.1** Trả về `boolean` rõ ràng từ `createNewProduct`, `createNewFlashSaleItem`, `createCustomerMember` để modal không xóa trắng form hoặc báo thành công ảo khi API thất bại.
- [x] **A4.2** Hoàn thiện `AdminProductsTab.tsx`: render đầy đủ các ô nhập còn thiếu trong modal thêm mới (`varietal`, `altitudeMasl`, `shortDescription`, `tastingNotes`), bổ sung sửa trực tiếp giá/tồn kho SKU phụ (`updateProductSkuApi`), sửa lỗi `NaN` khi `editStock` rỗng và bỏ gọi API theo từng phím ở ô giá.
- [x] **A4.3** Hoàn thiện `AdminFlashSaleTab.tsx`: sửa lỗi lệch múi giờ UTC `-7h` ở `datetime-local`, đồng bộ `fsProductId`, thêm empty-state, hoàn thiện toast/reload khi Force Release và bỏ gọi `PATCH` theo từng phím.
- [x] **A4.4** Sửa KPI doanh thu & số đơn đã thanh toán trên `AdminOverviewTab.tsx` (loại trừ `PENDING_PAYMENT` và `REFUNDED`), cộng tồn kho toàn bộ SKU, thêm dòng empty-state, tách filter bảng tổng quan khỏi `AdminOrdersTab`, và sửa chuông `AdminHeader` chỉ báo đơn `PAID`.
- [x] **A4.5** Sửa `AdminSettingsTab.tsx` & `AdminReviewsTab.tsx`: khóa nút toggle khi đang lưu, cập nhật state từ `res.data` chuẩn hóa của BE, đồng bộ loading state cho tab `NEWSLETTER` và sửa icon/badge phương thức trên `AdminPaymentsTab.tsx`.

---

## Phần B — Chừa lại cho giai đoạn Kiểm thử QA (Ghi nhận vào Google Sheet / Excel)

- [ ] **QA-1** Validate biên Voucher (`PERCENT > 100%`, `expiresAt <= startsAt`, nhập trùng `code` ghi đè `usedCount`).
- [ ] **QA-2** Admin đổi trạng thái đơn hàng tùy ý (`DELIVERED` → `PENDING_PAYMENT`), không tự hoàn kho khi đổi trạng thái qua `/admin/orders/*/status`, quên bỏ tick `selectedCodes` khi đổi filter.
- [ ] **QA-3** Double-fetch phân trang khi đổi filter hoặc `pageSize` ở `page > 0`; chưa phân trang ở `AdminVouchersTab` & `AdminReviewsTab`.
- [ ] **QA-4** Lỗ hổng bảo mật Gateway / IDOR trên các route guest order/flash-sale và kiểm tra `@Version` optimistic locking trên `Product` khi sửa song song.
- [ ] **QA-5** Hủy đơn `PAID` chưa tự gọi hoàn tiền `payment-service`; hoàn tiền Admin chưa trừ `ordersCount`/`totalSpent` bên `auth-service`; tích hợp MoMo thật (hiện dùng URL sandbox/giả lập).
- [ ] **QA-6** Responsive & UX phụ: thanh tìm kiếm Header ẩn ở `md–lg` (`768px–1279px`), nút Sync ẩn dưới `1280px`, `Footer` link danh mục chưa gắn filter sẵn, `AdminAuditLogsTab` thiếu pill `VOUCHER`/`REVIEW`/`PAYMENT_OUTBOX` và filter `action`, `OrdersPage` modal in hóa đơn hiển thị tĩnh.
- [ ] **QA-7** Kích hoạt OTP Email khi đăng ký mới / nút gửi lại OTP trực tiếp ở Quên mật khẩu / OAuth Google Login.

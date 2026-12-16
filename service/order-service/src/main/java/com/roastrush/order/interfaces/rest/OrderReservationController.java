package com.roastrush.order.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import com.roastrush.order.application.dto.*;
import com.roastrush.order.application.service.AnalyticsService;
import com.roastrush.order.application.service.OrderReservationService;
import com.roastrush.order.domain.entity.StockReservationEntity;
import com.roastrush.order.domain.model.OrderStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrderReservationController {

    private final OrderReservationService orderReservationService;
    private final AnalyticsService analyticsService;

    @PostMapping("/orders/reserve")
    public ResponseEntity<ApiResponse<ReserveOrderResponse>> createOrderWithReservation(
            @Valid @RequestBody CreateReservationOrderRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã tạo đơn hàng & giữ chỗ Flash Sale trong 15 phút.",
                orderReservationService.createOrderWithReservation(request)
        ));
    }

    @GetMapping("/orders/my")
    public ResponseEntity<ApiResponse<List<OrderDto>>> listMyOrders(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(required = false) String userId
    ) {
        String resolvedUserId = StringUtils.hasText(userId) ? userId : headerUserId;
        if (!StringUtils.hasText(resolvedUserId)) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.listOrdersByUser(resolvedUserId)));
    }

    @GetMapping("/orders/track")
    public ResponseEntity<ApiResponse<OrderDto>> trackPublicOrder(
            @RequestParam String orderCode,
            @RequestParam String phone
    ) {
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.trackPublicOrder(orderCode, phone)));
    }

    @GetMapping("/orders/{orderCode}")
    public ResponseEntity<ApiResponse<OrderDto>> getOrderByCode(
            @PathVariable String orderCode,
            @RequestHeader(value = "X-User-Id", required = false) String actorUserId,
            @RequestHeader(value = "X-User-Role", required = false) String actorRole
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderReservationService.getOrderByCode(orderCode, actorUserId, actorRole)
        ));
    }

    @PutMapping("/orders/{orderCode}/checkout-details")
    public ResponseEntity<ApiResponse<OrderDto>> updateOrderCheckoutDetails(
            @PathVariable String orderCode,
            @RequestHeader(value = "X-User-Id", required = false) String actorUserId,
            @RequestHeader(value = "X-User-Role", required = false) String actorRole,
            @Valid @RequestBody UpdateOrderCheckoutRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật thông tin giao hàng & tổng tiền đơn hàng.",
                orderReservationService.updateOrderCheckoutDetails(orderCode, actorUserId, actorRole, request)
        ));
    }

    @PostMapping("/orders/{orderCode}/cancel")
    public ResponseEntity<ApiResponse<OrderDto>> cancelOrder(
            @PathVariable String orderCode,
            @RequestHeader(value = "X-User-Id", required = false) String actorUserId,
            @RequestHeader(value = "X-User-Role", required = false) String actorRole
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hủy đơn hàng.",
                orderReservationService.cancelOrderByCustomer(orderCode, actorUserId, actorRole)
        ));
    }

    @PostMapping("/reservations/{id}/cancel")
    public ResponseEntity<ApiResponse<StockReservationEntity>> cancelReservation(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Id", required = false) String actorUserId,
            @RequestHeader(value = "X-User-Role", required = false) String actorRole
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hủy phiên giữ chỗ.",
                orderReservationService.forceReleaseReservation(id, actorUserId, actorRole)
        ));
    }

    @GetMapping(value = "/admin/orders", params = "!page")
    public ResponseEntity<ApiResponse<List<OrderDto>>> listOrders() {
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.listOrders()));
    }

    @GetMapping(value = "/admin/orders", params = "page")
    public ResponseEntity<ApiResponse<PageResponse<OrderDto>>> listOrdersPage(
            @RequestParam int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "CREATED_DESC") String sort
    ) {
        String effectiveKeyword = StringUtils.hasText(keyword) ? keyword : q;
        return ResponseEntity.ok(ApiResponse.ok(
                orderReservationService.listOrdersPage(page, size, effectiveKeyword, status, sort)
        ));
    }

    @GetMapping("/admin/orders/export")
    public ResponseEntity<byte[]> exportOrdersCsv(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "CREATED_DESC") String sort
    ) {
        byte[] csvBytes = orderReservationService.exportOrdersCsv(keyword, status, sort);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"roastrush-orders.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    @PatchMapping("/admin/orders/{orderCode}/status")
    public ResponseEntity<ApiResponse<OrderDto>> updateOrderStatus(
            @PathVariable String orderCode,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật trạng thái đơn hàng.",
                orderReservationService.updateOrderStatus(orderCode, request.getStatus(), actorId, actorEmail)
        ));
    }

    @PostMapping("/admin/orders/bulk-status")
    public ResponseEntity<ApiResponse<Integer>> bulkUpdateOrderStatus(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody BulkUpdateOrderStatusRequest request
    ) {
        int updated = orderReservationService.bulkUpdateStatus(
                request.getOrderCodes(), request.getStatus(), actorId, actorEmail
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật hàng loạt đơn hàng.", updated));
    }

    @GetMapping("/admin/analytics/overview")
    public ResponseEntity<ApiResponse<AdminAnalyticsOverviewDto>> getAnalyticsOverview(
            @RequestParam(defaultValue = "7D") String range
    ) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getOverview(range)));
    }

    @GetMapping("/admin/reservations/active")
    public ResponseEntity<ApiResponse<List<StockReservationEntity>>> listActiveReservations() {
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.listActiveReservations()));
    }

    @PostMapping("/admin/reservations/{id}/release")
    public ResponseEntity<ApiResponse<StockReservationEntity>> forceReleaseReservation(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã thu hồi phiên giữ chỗ.",
                orderReservationService.forceReleaseReservationByAdmin(id, actorId, actorEmail)
        ));
    }

    @PostMapping("/admin/reservations/sweep-expired")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> sweepExpiredReservations(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        int expiredCount = orderReservationService.sweepExpiredReservationsByAdmin(actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("expiredCount", expiredCount)));
    }

    /**
     * Internal service-to-service endpoints invoked by payment-service.
     */
    @GetMapping("/internal/orders/{orderCode}")
    public ResponseEntity<ApiResponse<OrderDto>> getOrderInternal(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.getOrderInternal(orderCode)));
    }

    @PostMapping("/internal/orders/{orderCode}/mark-paid")
    public ResponseEntity<ApiResponse<OrderDto>> markOrderPaid(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok("Đã xác nhận thanh toán đơn hàng.", orderReservationService.markOrderPaid(orderCode)));
    }

    @PostMapping("/internal/orders/{orderCode}/confirm-cod")
    public ResponseEntity<ApiResponse<OrderDto>> confirmCodOrder(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã xác nhận đơn hàng thanh toán khi nhận hàng (COD).",
                orderReservationService.confirmCodOrder(orderCode)
        ));
    }

    @PostMapping("/internal/orders/{orderCode}/mark-refunded")
    public ResponseEntity<ApiResponse<OrderDto>> markOrderRefunded(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hoàn tiền và hoàn tồn kho đơn hàng.",
                orderReservationService.markOrderRefunded(orderCode)
        ));
    }
}

package com.roastrush.order.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.order.application.dto.*;
import com.roastrush.order.application.service.AnalyticsService;
import com.roastrush.order.application.service.OrderReservationService;
import com.roastrush.order.domain.entity.StockReservationEntity;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

    @PostMapping("/orders/{orderCode}/cancel")
    public ResponseEntity<ApiResponse<OrderDto>> cancelOrder(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hủy đơn hàng.",
                orderReservationService.cancelOrderByCustomer(orderCode)
        ));
    }

    @PostMapping("/reservations/{id}/cancel")
    public ResponseEntity<ApiResponse<StockReservationEntity>> cancelReservation(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hủy phiên giữ chỗ.",
                orderReservationService.forceReleaseReservation(id)
        ));
    }

    @GetMapping("/admin/orders")
    public ResponseEntity<ApiResponse<List<OrderDto>>> listOrders() {
        return ResponseEntity.ok(ApiResponse.ok(orderReservationService.listOrders()));
    }

    @PatchMapping("/admin/orders/{orderCode}/status")
    public ResponseEntity<ApiResponse<OrderDto>> updateOrderStatus(
            @PathVariable String orderCode,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật trạng thái đơn hàng.",
                orderReservationService.updateOrderStatus(orderCode, request.getStatus())
        ));
    }

    @PostMapping("/admin/orders/bulk-status")
    public ResponseEntity<ApiResponse<Integer>> bulkUpdateOrderStatus(
            @Valid @RequestBody BulkUpdateOrderStatusRequest request
    ) {
        int updated = orderReservationService.bulkUpdateStatus(request.getOrderCodes(), request.getStatus());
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
    public ResponseEntity<ApiResponse<StockReservationEntity>> forceReleaseReservation(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã thu hồi phiên giữ chỗ.",
                orderReservationService.forceReleaseReservation(id)
        ));
    }

    @PostMapping("/admin/reservations/sweep-expired")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> sweepExpiredReservations() {
        int expiredCount = orderReservationService.expireOverdueReservations();
        return ResponseEntity.ok(ApiResponse.ok(Map.of("expiredCount", expiredCount)));
    }

    /**
     * Internal service-to-service callback invoked by payment-service after HMAC-verified settlement.
     */
    @PostMapping("/internal/orders/{orderCode}/mark-paid")
    public ResponseEntity<ApiResponse<OrderDto>> markOrderPaid(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok("Đã xác nhận thanh toán đơn hàng.", orderReservationService.markOrderPaid(orderCode)));
    }
}

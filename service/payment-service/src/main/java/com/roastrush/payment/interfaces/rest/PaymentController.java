package com.roastrush.payment.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import com.roastrush.payment.application.dto.*;
import com.roastrush.payment.application.service.PaymentWebhookService;
import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import com.roastrush.payment.domain.model.PaymentProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentWebhookService paymentWebhookService;

    @PostMapping("/payments/initiate")
    public ResponseEntity<ApiResponse<InitiatePaymentResponse>> initiatePayment(
            @Valid @RequestBody InitiatePaymentRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã khởi tạo giao dịch thanh toán.",
                paymentWebhookService.initiatePayment(request)
        ));
    }

    @PostMapping("/payments/webhook")
    public ResponseEntity<ApiResponse<PaymentWebhookResponse>> handleWebhook(
            @Valid @RequestBody PaymentWebhookRequest request
    ) {
        PaymentWebhookResponse response = paymentWebhookService.processWebhook(request);
        String msg = response.isIdempotentReplay()
                ? "Giao dịch đã được xử lý trước đó (Idempotent Replay)."
                : "Xác thực chữ ký HMAC & thanh toán đơn hàng thành công.";
        return ResponseEntity.ok(ApiResponse.ok(msg, response));
    }

    @GetMapping("/payments/status/{orderCode}")
    public ResponseEntity<ApiResponse<PaymentStatusDto>> getPaymentStatus(@PathVariable String orderCode) {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.getPaymentStatusByOrderCode(orderCode)));
    }

    @GetMapping("/settings/public")
    public ResponseEntity<ApiResponse<PublicSettingsDto>> getPublicSettings() {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.getPublicSettings()));
    }

    @GetMapping(value = "/admin/payments/transactions", params = "!page")
    public ResponseEntity<ApiResponse<List<PaymentTransactionEntity>>> listTransactions() {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.listTransactions()));
    }

    @GetMapping(value = "/admin/payments/transactions", params = "page")
    public ResponseEntity<ApiResponse<PageResponse<PaymentTransactionEntity>>> listTransactionsPage(
            @RequestParam int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) PaymentProvider provider,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "PROCESSED_DESC") String sort
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                paymentWebhookService.listTransactionsPage(page, size, keyword, provider, status, sort)
        ));
    }

    @PostMapping("/admin/payments/{transactionId}/refund")
    public ResponseEntity<ApiResponse<PaymentTransactionEntity>> refundTransaction(
            @PathVariable String transactionId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody(required = false) RefundPaymentRequest request
    ) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hoàn tiền giao dịch và cập nhật đơn hàng sang REFUNDED.",
                paymentWebhookService.refundTransaction(transactionId, reason, actorId, actorEmail)
        ));
    }

    @GetMapping("/admin/settings")
    public ResponseEntity<ApiResponse<SystemSettingsDto>> getSettings() {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.getSettings()));
    }

    @PutMapping("/admin/settings")
    public ResponseEntity<ApiResponse<SystemSettingsDto>> updateSettings(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody SystemSettingsDto dto
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu cấu hình vận hành hệ thống.",
                paymentWebhookService.updateSettings(dto, actorId, actorEmail)
        ));
    }
}

package com.roastrush.payment.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import com.roastrush.payment.application.dto.*;
import com.roastrush.payment.application.service.PaymentWebhookService;
import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import com.roastrush.payment.domain.entity.SettlementOutboxEntity;
import com.roastrush.payment.domain.model.PaymentProvider;
import jakarta.servlet.http.HttpServletRequest;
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
public class PaymentController {

    private final PaymentWebhookService paymentWebhookService;

    @PostMapping("/payments/initiate")
    public ResponseEntity<ApiResponse<InitiatePaymentResponse>> initiatePayment(
            @Valid @RequestBody InitiatePaymentRequest request,
            HttpServletRequest servletRequest
    ) {
        String forwarded = servletRequest.getHeader("X-Forwarded-For");
        String clientIp = StringUtils.hasText(forwarded)
                ? forwarded.split(",")[0].trim()
                : servletRequest.getRemoteAddr();
        InitiatePaymentResponse response = paymentWebhookService.initiatePayment(request, clientIp);
        String msg = response.isCodConfirmed()
                ? "Đã xác nhận đặt hàng thanh toán khi nhận hàng (COD)."
                : "Đã khởi tạo giao dịch thanh toán.";
        return ResponseEntity.ok(ApiResponse.ok(msg, response));
    }

    @GetMapping("/payments/vnpay-ipn")
    public ResponseEntity<Map<String, String>> handleVnPayIpn(@RequestParam Map<String, String> params) {
        return ResponseEntity.ok(paymentWebhookService.handleVnPayIpn(params));
    }

    @GetMapping("/payments/vnpay-return")
    public ResponseEntity<ApiResponse<VnPayReturnResultDto>> handleVnPayReturn(
            @RequestParam Map<String, String> params
    ) {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.handleVnPayReturn(params)));
    }

    @PostMapping("/payments/vietqr-webhook")
    public ResponseEntity<ApiResponse<PaymentWebhookResponse>> handleVietQrWebhook(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Webhook-Token", required = false) String webhookToken,
            @RequestBody VietQrWebhookRequest request
    ) {
        PaymentWebhookResponse response = paymentWebhookService.processVietQrWebhook(
                authorization, webhookToken, request
        );
        String msg = response.isIdempotentReplay()
                ? "Giao dịch VietQR đã được đối soát trước đó."
                : "Đã nhận biến động chuyển khoản VietQR & xác nhận thanh toán.";
        return ResponseEntity.ok(ApiResponse.ok(msg, response));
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

    @GetMapping("/admin/payments/outbox")
    public ResponseEntity<ApiResponse<List<SettlementOutboxEntity>>> listOutboxEntries(
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(paymentWebhookService.listOutboxEntries(status)));
    }

    @PostMapping("/admin/payments/outbox/{outboxId}/retry")
    public ResponseEntity<ApiResponse<SettlementOutboxEntity>> retryOutboxEntry(
            @PathVariable String outboxId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã thực hiện gửi lại bản ghi Settlement Outbox.",
                paymentWebhookService.retryOutboxEntry(outboxId, actorId, actorEmail)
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

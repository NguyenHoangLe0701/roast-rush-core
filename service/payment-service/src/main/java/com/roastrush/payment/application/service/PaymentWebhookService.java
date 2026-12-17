package com.roastrush.payment.application.service;

import com.roastrush.common.dto.PageResponse;
import com.roastrush.common.exception.AppException;
import com.roastrush.payment.application.dto.*;
import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import com.roastrush.payment.domain.entity.SettlementOutboxEntity;
import com.roastrush.payment.domain.entity.SystemSettingsEntity;
import com.roastrush.payment.domain.model.PaymentErrorCode;
import com.roastrush.payment.domain.model.PaymentProvider;
import com.roastrush.payment.domain.model.PaymentStatus;
import com.roastrush.payment.domain.repository.PaymentTransactionRepository;
import com.roastrush.payment.domain.repository.SettlementOutboxRepository;
import com.roastrush.payment.domain.repository.SystemSettingsRepository;
import com.roastrush.payment.infrastructure.client.DownstreamSettlementClient;
import com.roastrush.payment.infrastructure.crypto.HmacSignatureService;
import com.roastrush.payment.infrastructure.crypto.VnPayGatewayHelper;
import com.roastrush.payment.infrastructure.messaging.PaymentKafkaEventPublisher;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private static final int MAX_OUTBOX_ATTEMPTS = 10;
    private static final Pattern ORDER_CODE_PATTERN = Pattern.compile("(RR-[A-Z0-9]{4,16})", Pattern.CASE_INSENSITIVE);

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SettlementOutboxRepository settlementOutboxRepository;
    private final SystemSettingsRepository systemSettingsRepository;
    private final HmacSignatureService hmacSignatureService;
    private final VnPayGatewayHelper vnPayGatewayHelper;
    private final DownstreamSettlementClient downstreamSettlementClient;
    private final ObjectProvider<PaymentKafkaEventPublisher> kafkaPublisherProvider;

    @Value("${app.payment.vnpay-tmn-code:ROASTRUSH01}")
    private String vnpayTmnCode;

    @Value("${app.payment.vnpay-pay-url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}")
    private String vnpayPayUrl;

    @Value("${app.payment.vnpay-hmac-secret}")
    private String vnpaySecret;

    @Value("${app.payment.vietqr-bank-id:VCB}")
    private String vietqrBankId;

    @Value("${app.payment.vietqr-account-no:1029384756}")
    private String vietqrAccountNo;

    @Value("${app.payment.vietqr-account-name:CTCP CA PHE DAC SAN ROASTRUSH}")
    private String vietqrAccountName;

    @Value("${app.payment.vietqr-webhook-token:roastrush_vietqr_sepay_webhook_token_2026}")
    private String vietqrWebhookToken;

    @Value("${app.payment.return-url:http://localhost:5173/orders}")
    private String paymentReturnUrl;

    @Transactional
    public InitiatePaymentResponse initiatePayment(InitiatePaymentRequest request) {
        return initiatePayment(request, "127.0.0.1");
    }

    @Transactional
    public InitiatePaymentResponse initiatePayment(InitiatePaymentRequest request, String clientIp) {
        SystemSettingsEntity settings = loadSettings();
        ensureProviderEnabled(settings, request.getProvider());

        long authoritativeAmountVnd = request.getAmountVnd();
        String resolvedUserId = request.getUserId();
        Optional<DownstreamSettlementClient.OrderSummary> orderOpt =
                downstreamSettlementClient.fetchOrderForPayment(request.getOrderCode());
        if (orderOpt.isPresent()) {
            DownstreamSettlementClient.OrderSummary order = orderOpt.get();
            if (!"PENDING_PAYMENT".equals(order.status())) {
                throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
            }
            if (request.getAmountVnd() > 0 && request.getAmountVnd() != order.totalPayableVnd()) {
                throw new AppException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
            }
            authoritativeAmountVnd = order.totalPayableVnd();
            if (!StringUtils.hasText(resolvedUserId)) {
                resolvedUserId = order.userId();
            }
        }

        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String txRef = request.getProvider().name() + "-" + request.getOrderCode() + "-" + suffix;
        String idempotencyKey = StringUtils.hasText(request.getIdempotencyKey())
                ? request.getIdempotencyKey()
                : UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(settings.getReservationTtlMinutes(), ChronoUnit.MINUTES);

        if (request.getProvider() == PaymentProvider.COD) {
            Optional<PaymentTransactionEntity> existingCodOpt =
                    paymentTransactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existingCodOpt.isEmpty()) {
                paymentTransactionRepository.save(PaymentTransactionEntity.builder()
                        .id("tx-" + UUID.randomUUID().toString().substring(0, 8))
                        .orderCode(request.getOrderCode())
                        .transactionRef(txRef)
                        .provider(PaymentProvider.COD)
                        .amountVnd(authoritativeAmountVnd)
                        .status(PaymentStatus.PROCESSING)
                        .idempotencyKey(idempotencyKey)
                        .signatureVerified(true)
                        .processedAt(Instant.now())
                        .build());
                boolean codUpdated = downstreamSettlementClient.notifyOrderCodConfirmed(request.getOrderCode());
                if (!codUpdated) {
                    throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE,
                            "Không thể xác nhận đơn hàng COD trên hệ thống đơn hàng.");
                }
                downstreamSettlementClient.notifyOrderEmail(
                        resolvedUserId, request.getOrderCode(), authoritativeAmountVnd, "COD_CONFIRMED"
                );
                publishKafkaEvent("ORDER_COD_CONFIRMED", request.getOrderCode(), resolvedUserId, authoritativeAmountVnd);
            } else {
                txRef = existingCodOpt.get().getTransactionRef();
                authoritativeAmountVnd = existingCodOpt.get().getAmountVnd();
            }

            return InitiatePaymentResponse.builder()
                    .transactionRef(txRef)
                    .provider(PaymentProvider.COD)
                    .amountVnd(authoritativeAmountVnd)
                    .transferContent(request.getOrderCode())
                    .idempotencyKey(idempotencyKey)
                    .expiresAt(expiresAt.toString())
                    .codConfirmed(true)
                    .status(PaymentStatus.PROCESSING)
                    .build();
        }

        Optional<PaymentTransactionEntity> existingOpt = paymentTransactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            txRef = existingOpt.get().getTransactionRef();
            authoritativeAmountVnd = existingOpt.get().getAmountVnd();
        } else {
            paymentTransactionRepository.save(PaymentTransactionEntity.builder()
                    .id("tx-" + UUID.randomUUID().toString().substring(0, 8))
                    .orderCode(request.getOrderCode())
                    .transactionRef(txRef)
                    .provider(request.getProvider())
                    .amountVnd(authoritativeAmountVnd)
                    .status(PaymentStatus.INITIATED)
                    .idempotencyKey(idempotencyKey)
                    .signatureVerified(false)
                    .build());
        }

        String qrImageUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                vietqrBankId,
                vietqrAccountNo,
                authoritativeAmountVnd,
                URLEncoder.encode(request.getOrderCode(), StandardCharsets.UTF_8),
                URLEncoder.encode(vietqrAccountName, StandardCharsets.UTF_8)
        );

        String paymentUrl;
        if (request.getProvider() == PaymentProvider.VNPAY) {
            paymentUrl = vnPayGatewayHelper.buildPaymentUrl(
                    vnpayPayUrl,
                    vnpayTmnCode,
                    vnpaySecret,
                    txRef,
                    request.getOrderCode(),
                    authoritativeAmountVnd,
                    paymentReturnUrl,
                    clientIp,
                    settings.getReservationTtlMinutes()
            );
        } else if (request.getProvider() == PaymentProvider.VIETQR) {
            paymentUrl = qrImageUrl;
        } else {
            String encodedReturnUrl = URLEncoder.encode(paymentReturnUrl, StandardCharsets.UTF_8);
            paymentUrl = "https://test-payment.momo.vn/v2/gateway/pay?txnRef=" + txRef
                    + "&amount=" + authoritativeAmountVnd
                    + "&orderInfo=" + URLEncoder.encode(request.getOrderCode(), StandardCharsets.UTF_8)
                    + "&returnUrl=" + encodedReturnUrl;
        }

        return InitiatePaymentResponse.builder()
                .transactionRef(txRef)
                .provider(request.getProvider())
                .paymentUrl(paymentUrl)
                .qrImageUrl(qrImageUrl)
                .amountVnd(authoritativeAmountVnd)
                .bankName(vietqrBankId)
                .accountNo(vietqrAccountNo)
                .accountName(vietqrAccountName)
                .transferContent(request.getOrderCode())
                .idempotencyKey(idempotencyKey)
                .expiresAt(expiresAt.toString())
                .codConfirmed(false)
                .status(PaymentStatus.INITIATED)
                .build();
    }

    @Transactional
    public PaymentWebhookResponse processWebhook(PaymentWebhookRequest request) {
        SystemSettingsEntity settings = loadSettings();
        ensureProviderEnabled(settings, request.getProvider());

        boolean shouldVerifyHmac = request.getProvider() == PaymentProvider.VNPAY
                ? settings.isVnpayVerifyHmac()
                : settings.isMomoVerifyHmac();

        if (shouldVerifyHmac) {
            String canonicalPayload = hmacSignatureService.buildCanonicalPayload(
                    request.getOrderCode(), request.getTransactionRef(), request.getAmountVnd()
            );
            boolean validSignature = hmacSignatureService.verify(
                    request.getProvider(), canonicalPayload, request.getSignature()
            );
            if (!validSignature) {
                throw new AppException(PaymentErrorCode.PAYMENT_INVALID_SIGNATURE);
            }
        }

        Optional<PaymentTransactionEntity> existingOpt = paymentTransactionRepository
                .findByIdempotencyKey(request.getIdempotencyKey());
        if (existingOpt.isPresent() && existingOpt.get().getStatus() == PaymentStatus.SUCCESS) {
            log.info("Idempotent webhook replay detected for key={}", request.getIdempotencyKey());
            return PaymentWebhookResponse.from(existingOpt.get(), true);
        }

        String resolvedUserId = request.getUserId();
        Optional<DownstreamSettlementClient.OrderSummary> orderOpt =
                downstreamSettlementClient.fetchOrderForPayment(request.getOrderCode());
        if (orderOpt.isPresent()) {
            DownstreamSettlementClient.OrderSummary order = orderOpt.get();
            if (!"PENDING_PAYMENT".equals(order.status())) {
                throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
            }
            if (request.getAmountVnd() != order.totalPayableVnd()) {
                throw new AppException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
            }
            if (!StringUtils.hasText(resolvedUserId)) {
                resolvedUserId = order.userId();
            }
        }

        PaymentTransactionEntity entity = existingOpt.orElseGet(() -> PaymentTransactionEntity.builder()
                .id("tx-" + UUID.randomUUID().toString().substring(0, 8))
                .orderCode(request.getOrderCode())
                .transactionRef(request.getTransactionRef())
                .provider(request.getProvider())
                .amountVnd(request.getAmountVnd())
                .idempotencyKey(request.getIdempotencyKey())
                .build());

        entity.setTransactionRef(request.getTransactionRef());
        entity.setProviderTransactionNo(request.getProviderTransactionNo());
        entity.setAmountVnd(request.getAmountVnd());
        entity.setStatus(PaymentStatus.SUCCESS);
        entity.setSignatureVerified(shouldVerifyHmac);
        entity.setProcessedAt(Instant.now());

        try {
            PaymentTransactionEntity saved = paymentTransactionRepository.saveAndFlush(entity);

            SettlementOutboxEntity outbox = SettlementOutboxEntity.builder()
                    .id("out-" + UUID.randomUUID().toString().substring(0, 8))
                    .orderCode(saved.getOrderCode())
                    .userId(resolvedUserId)
                    .amountVnd(saved.getAmountVnd())
                    .status("PENDING")
                    .attempts(0)
                    .nextRetryAt(Instant.now())
                    .build();
            settlementOutboxRepository.save(outbox);
            dispatchOutboxEntry(outbox);

            return PaymentWebhookResponse.from(saved, false);
        } catch (DataIntegrityViolationException ex) {
            PaymentTransactionEntity raced = paymentTransactionRepository
                    .findByIdempotencyKey(request.getIdempotencyKey())
                    .orElseThrow(() -> ex);
            return PaymentWebhookResponse.from(raced, true);
        }
    }

    @Transactional
    public Map<String, String> handleVnPayIpn(Map<String, String> params) {
        SystemSettingsEntity settings = loadSettings();
        if (settings.isVnpayVerifyHmac() && !vnPayGatewayHelper.verifyParams(params, vnpaySecret)) {
            return Map.of("RspCode", "97", "Message", "Invalid Signature");
        }
        String txnRef = params.get("vnp_TxnRef");
        if (!StringUtils.hasText(txnRef)) {
            return Map.of("RspCode", "01", "Message", "Order not Found");
        }
        Optional<PaymentTransactionEntity> txOpt = paymentTransactionRepository.findByTransactionRef(txnRef);
        if (txOpt.isEmpty()) {
            return Map.of("RspCode", "01", "Message", "Order not Found");
        }
        PaymentTransactionEntity tx = txOpt.get();
        long amountVnd;
        try {
            amountVnd = Long.parseLong(params.getOrDefault("vnp_Amount", "0")) / 100L;
        } catch (NumberFormatException ex) {
            return Map.of("RspCode", "04", "Message", "Invalid Amount");
        }
        if (amountVnd != tx.getAmountVnd()) {
            return Map.of("RspCode", "04", "Message", "Invalid Amount");
        }
        if (tx.getStatus() == PaymentStatus.SUCCESS) {
            return Map.of("RspCode", "02", "Message", "Order already confirmed");
        }

        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        boolean isSuccess = "00".equals(responseCode)
                && (!StringUtils.hasText(transactionStatus) || "00".equals(transactionStatus));
        if (isSuccess) {
            settleVnPayTransaction(tx, params.get("vnp_TransactionNo"));
        } else {
            tx.setStatus(PaymentStatus.FAILED);
            tx.setProviderTransactionNo(params.get("vnp_TransactionNo"));
            tx.setProcessedAt(Instant.now());
            paymentTransactionRepository.save(tx);
        }
        return Map.of("RspCode", "00", "Message", "Confirm Success");
    }

    @Transactional
    public VnPayReturnResultDto handleVnPayReturn(Map<String, String> params) {
        boolean verified = vnPayGatewayHelper.verifyParams(params, vnpaySecret);
        String txnRef = params.get("vnp_TxnRef");
        String responseCode = params.get("vnp_ResponseCode");
        String txNo = params.get("vnp_TransactionNo");
        long amountVnd = 0L;
        try {
            amountVnd = Long.parseLong(params.getOrDefault("vnp_Amount", "0")) / 100L;
        } catch (NumberFormatException ignored) {
            // Keep 0 on malformed amount query
        }

        if (!verified) {
            return VnPayReturnResultDto.builder()
                    .verified(false)
                    .success(false)
                    .transactionRef(txnRef)
                    .providerTransactionNo(txNo)
                    .responseCode(responseCode)
                    .amountVnd(amountVnd)
                    .message("Chữ ký phản hồi VNPay HMAC-SHA512 không hợp lệ.")
                    .build();
        }

        Optional<PaymentTransactionEntity> txOpt = StringUtils.hasText(txnRef)
                ? paymentTransactionRepository.findByTransactionRef(txnRef)
                : Optional.empty();
        String orderCode = txOpt.map(PaymentTransactionEntity::getOrderCode).orElse(null);

        boolean paidOk = "00".equals(responseCode);
        if (paidOk && txOpt.isPresent()) {
            PaymentTransactionEntity tx = txOpt.get();
            if (amountVnd > 0 && amountVnd == tx.getAmountVnd() && tx.getStatus() != PaymentStatus.SUCCESS) {
                settleVnPayTransaction(tx, txNo);
            }
        }

        return VnPayReturnResultDto.builder()
                .verified(true)
                .success(paidOk)
                .orderCode(orderCode)
                .transactionRef(txnRef)
                .providerTransactionNo(txNo)
                .responseCode(responseCode)
                .amountVnd(amountVnd)
                .message(paidOk
                        ? "Thanh toán VNPay thành công và đã đối soát chữ ký HMAC-SHA512."
                        : "Giao dịch VNPay chưa hoàn tất (mã phản hồi: " + responseCode + ").")
                .build();
    }

    @Transactional
    public PaymentWebhookResponse processVietQrWebhook(
            String authorizationHeader,
            String webhookTokenHeader,
            VietQrWebhookRequest request
    ) {
        if (!isValidVietQrWebhookToken(authorizationHeader, webhookTokenHeader)) {
            throw new AppException(PaymentErrorCode.PAYMENT_INVALID_SIGNATURE);
        }
        String orderCode = extractOrderCode(request);
        if (!StringUtils.hasText(orderCode)) {
            throw new AppException(PaymentErrorCode.PAYMENT_NOT_FOUND,
                    "Không tìm thấy mã đơn hàng (RR-XXXXXX) trong nội dung chuyển khoản VietQR.");
        }

        String refPart = StringUtils.hasText(request.getReferenceCode())
                ? request.getReferenceCode().trim()
                : StringUtils.hasText(request.getId()) ? request.getId().trim() : UUID.randomUUID().toString();
        String idempotencyKey = "VIETQR-" + refPart;

        Optional<PaymentTransactionEntity> existingOpt =
                paymentTransactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent() && existingOpt.get().getStatus() == PaymentStatus.SUCCESS) {
            return PaymentWebhookResponse.from(existingOpt.get(), true);
        }

        String resolvedUserId = null;
        Optional<DownstreamSettlementClient.OrderSummary> orderOpt =
                downstreamSettlementClient.fetchOrderForPayment(orderCode);
        if (orderOpt.isPresent()) {
            DownstreamSettlementClient.OrderSummary order = orderOpt.get();
            if (!"PENDING_PAYMENT".equals(order.status())) {
                throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
            }
            if (request.getTransferAmount() < order.totalPayableVnd()) {
                throw new AppException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
            }
            resolvedUserId = order.userId();
        }

        String txRef = "VIETQR-" + orderCode + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        PaymentTransactionEntity saved = paymentTransactionRepository.saveAndFlush(
                PaymentTransactionEntity.builder()
                        .id("tx-" + UUID.randomUUID().toString().substring(0, 8))
                        .orderCode(orderCode)
                        .transactionRef(txRef)
                        .providerTransactionNo(refPart)
                        .provider(PaymentProvider.VIETQR)
                        .amountVnd(request.getTransferAmount())
                        .status(PaymentStatus.SUCCESS)
                        .idempotencyKey(idempotencyKey)
                        .signatureVerified(true)
                        .processedAt(Instant.now())
                        .build()
        );

        SettlementOutboxEntity outbox = SettlementOutboxEntity.builder()
                .id("out-" + UUID.randomUUID().toString().substring(0, 8))
                .orderCode(saved.getOrderCode())
                .userId(resolvedUserId)
                .amountVnd(saved.getAmountVnd())
                .status("PENDING")
                .attempts(0)
                .nextRetryAt(Instant.now())
                .build();
        settlementOutboxRepository.save(outbox);
        dispatchOutboxEntry(outbox);

        return PaymentWebhookResponse.from(saved, false);
    }

    private void settleVnPayTransaction(PaymentTransactionEntity tx, String providerTransactionNo) {
        tx.setStatus(PaymentStatus.SUCCESS);
        tx.setProviderTransactionNo(providerTransactionNo);
        tx.setSignatureVerified(true);
        tx.setProcessedAt(Instant.now());
        PaymentTransactionEntity saved = paymentTransactionRepository.saveAndFlush(tx);

        String resolvedUserId = downstreamSettlementClient.fetchOrderForPayment(saved.getOrderCode())
                .map(DownstreamSettlementClient.OrderSummary::userId)
                .orElse(null);

        SettlementOutboxEntity outbox = SettlementOutboxEntity.builder()
                .id("out-" + UUID.randomUUID().toString().substring(0, 8))
                .orderCode(saved.getOrderCode())
                .userId(resolvedUserId)
                .amountVnd(saved.getAmountVnd())
                .status("PENDING")
                .attempts(0)
                .nextRetryAt(Instant.now())
                .build();
        settlementOutboxRepository.save(outbox);
        dispatchOutboxEntry(outbox);
    }

    private boolean isValidVietQrWebhookToken(String authorizationHeader, String webhookTokenHeader) {
        String candidate = null;
        if (StringUtils.hasText(webhookTokenHeader)) {
            candidate = webhookTokenHeader.trim();
        } else if (StringUtils.hasText(authorizationHeader)) {
            String trimmed = authorizationHeader.trim();
            if (trimmed.regionMatches(true, 0, "Apikey ", 0, 7)) {
                candidate = trimmed.substring(7).trim();
            } else if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
                candidate = trimmed.substring(7).trim();
            }
        }
        if (!StringUtils.hasText(candidate) || !StringUtils.hasText(vietqrWebhookToken)) {
            return false;
        }
        return MessageDigest.isEqual(
                vietqrWebhookToken.trim().getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String extractOrderCode(VietQrWebhookRequest request) {
        for (String source : new String[]{request.getCode(), request.getContent(), request.getDescription()}) {
            if (!StringUtils.hasText(source)) {
                continue;
            }
            Matcher matcher = ORDER_CODE_PATTERN.matcher(source);
            if (matcher.find()) {
                return matcher.group(1).toUpperCase(Locale.ROOT);
            }
        }
        return null;
    }

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void retryPendingSettlements() {
        List<SettlementOutboxEntity> due = settlementOutboxRepository
                .findByStatusAndNextRetryAtBefore("PENDING", Instant.now());
        for (SettlementOutboxEntity entry : due) {
            dispatchOutboxEntry(entry);
        }
    }

    private void dispatchOutboxEntry(SettlementOutboxEntity entry) {
        boolean orderUpdated = downstreamSettlementClient.notifyOrderPaid(entry.getOrderCode());
        boolean customerUpdated = downstreamSettlementClient.notifyCustomerPurchase(
                entry.getUserId(), entry.getAmountVnd()
        );
        if (orderUpdated && customerUpdated) {
            entry.setStatus("DELIVERED");
            entry.setLastError(null);
            downstreamSettlementClient.notifyOrderEmail(
                    entry.getUserId(), entry.getOrderCode(), entry.getAmountVnd(), "PAID"
            );
            publishKafkaEvent("ORDER_PAID", entry.getOrderCode(), entry.getUserId(), entry.getAmountVnd());
        } else {
            int nextAttempts = entry.getAttempts() + 1;
            entry.setAttempts(nextAttempts);
            entry.setLastError("Downstream settlement failed (orderPaid=" + orderUpdated + ", customer=" + customerUpdated + ")");
            entry.setNextRetryAt(Instant.now().plus(15L * nextAttempts, ChronoUnit.SECONDS));
            if (nextAttempts >= MAX_OUTBOX_ATTEMPTS) {
                entry.setStatus("FAILED");
            }
        }
        settlementOutboxRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public PaymentStatusDto getPaymentStatusByOrderCode(String orderCode) {
        PaymentTransactionEntity tx = paymentTransactionRepository
                .findTopByOrderCodeOrderByProcessedAtDesc(orderCode)
                .or(() -> paymentTransactionRepository.findTopByOrderCodeOrderByCreatedAtDesc(orderCode))
                .orElseThrow(() -> new AppException(PaymentErrorCode.PAYMENT_NOT_FOUND));

        return PaymentStatusDto.builder()
                .orderCode(tx.getOrderCode())
                .transactionRef(tx.getTransactionRef())
                .provider(tx.getProvider())
                .amountVnd(tx.getAmountVnd())
                .status(tx.getStatus())
                .processedAt(tx.getProcessedAt() != null ? tx.getProcessedAt().toString() : null)
                .build();
    }

    @Transactional(readOnly = true)
    public List<SettlementOutboxEntity> listOutboxEntries(String statusFilter) {
        if (!StringUtils.hasText(statusFilter) || "ALL".equalsIgnoreCase(statusFilter.trim())) {
            return settlementOutboxRepository.findAllByOrderByCreatedAtDesc();
        }
        return settlementOutboxRepository.findByStatusOrderByCreatedAtDesc(
                statusFilter.trim().toUpperCase(Locale.ROOT)
        );
    }

    @Transactional
    public SettlementOutboxEntity retryOutboxEntry(String outboxId, String actorId, String actorEmail) {
        SettlementOutboxEntity entry = settlementOutboxRepository.findById(outboxId)
                .orElseThrow(() -> new AppException(PaymentErrorCode.PAYMENT_NOT_FOUND,
                        "Không tìm thấy bản ghi Outbox cần gửi lại."));
        String previousStatus = entry.getStatus();
        entry.setStatus("PENDING");
        entry.setNextRetryAt(Instant.now());
        dispatchOutboxEntry(entry);
        downstreamSettlementClient.recordAuditLog(
                actorId,
                actorEmail,
                "OUTBOX_RETRIED",
                "PAYMENT_OUTBOX",
                outboxId,
                "Thử gửi lại Settlement Outbox cho đơn " + entry.getOrderCode(),
                "status=" + previousStatus + ",attempts=" + entry.getAttempts(),
                "status=" + entry.getStatus()
        );
        return entry;
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionEntity> listTransactions() {
        return paymentTransactionRepository.findAll();
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentTransactionEntity> listTransactionsPage(
            int page,
            int size,
            String keyword,
            PaymentProvider provider,
            String statusFilter,
            String sortBy
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Sort sort = switch (sortBy != null ? sortBy.toUpperCase(Locale.ROOT) : "PROCESSED_DESC") {
            case "AMOUNT_DESC" -> Sort.by(Sort.Direction.DESC, "amountVnd");
            case "CREATED_DESC" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        Specification<PaymentTransactionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (provider != null) {
                predicates.add(cb.equal(root.get("provider"), provider));
            }
            if (StringUtils.hasText(statusFilter) && !"ALL".equalsIgnoreCase(statusFilter.trim())) {
                String normalized = statusFilter.trim().toUpperCase(Locale.ROOT);
                if ("PENDING".equals(normalized)) {
                    predicates.add(root.get("status").in(PaymentStatus.INITIATED, PaymentStatus.PROCESSING));
                } else {
                    try {
                        PaymentStatus parsed = PaymentStatus.valueOf(normalized);
                        predicates.add(cb.equal(root.get("status"), parsed));
                    } catch (IllegalArgumentException ignored) {
                        // Ignore unknown filter value gracefully
                    }
                }
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("transactionRef")), pattern),
                        cb.like(cb.lower(root.get("idempotencyKey")), pattern),
                        cb.like(cb.lower(root.get("providerTransactionNo")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<PaymentTransactionEntity> result = paymentTransactionRepository.findAll(spec, pageable);
        return PageResponse.of(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public PublicSettingsDto getPublicSettings() {
        SystemSettingsEntity s = loadSettings();
        return PublicSettingsDto.builder()
                .reservationTtlMinutes(s.getReservationTtlMinutes())
                .freeShippingThresholdVnd(s.getFreeShippingThresholdVnd())
                .vnpayEnabled(s.isVnpayEnabled())
                .momoEnabled(s.isMomoEnabled())
                .codEnabled(s.isCodEnabled())
                .vietqrEnabled(s.isVietqrEnabled())
                .build();
    }

    @Transactional(readOnly = true)
    public SystemSettingsDto getSettings() {
        SystemSettingsEntity s = loadSettings();
        return SystemSettingsDto.builder()
                .reservationTtlMinutes(s.getReservationTtlMinutes())
                .freeShippingThresholdVnd(s.getFreeShippingThresholdVnd())
                .vnpayEnabled(s.isVnpayEnabled())
                .vnpayVerifyHmac(s.isVnpayVerifyHmac())
                .momoEnabled(s.isMomoEnabled())
                .momoVerifyHmac(s.isMomoVerifyHmac())
                .codEnabled(s.isCodEnabled())
                .vietqrEnabled(s.isVietqrEnabled())
                .build();
    }

    @Transactional
    public PaymentTransactionEntity refundTransaction(
            String transactionId,
            String reason,
            String actorId,
            String actorEmail
    ) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new AppException(PaymentErrorCode.PAYMENT_NOT_FOUND));

        if (tx.getStatus() != PaymentStatus.SUCCESS) {
            throw new AppException(PaymentErrorCode.PAYMENT_CANNOT_REFUND);
        }

        PaymentStatus previousStatus = tx.getStatus();
        tx.setStatus(PaymentStatus.REFUNDED);
        tx.setProcessedAt(Instant.now());
        PaymentTransactionEntity saved = paymentTransactionRepository.save(tx);

        downstreamSettlementClient.notifyOrderRefunded(saved.getOrderCode());
        settlementOutboxRepository.findByOrderCode(saved.getOrderCode()).stream()
                .findFirst()
                .ifPresent(outbox -> {
                    downstreamSettlementClient.notifyOrderEmail(
                            outbox.getUserId(), saved.getOrderCode(), saved.getAmountVnd(), "REFUNDED"
                    );
                    publishKafkaEvent("ORDER_REFUNDED", saved.getOrderCode(), outbox.getUserId(), saved.getAmountVnd());
                });
        String detailReason = StringUtils.hasText(reason) ? " (Lý do: " + reason.trim() + ")" : "";
        downstreamSettlementClient.recordAuditLog(
                actorId,
                actorEmail,
                "PAYMENT_REFUNDED",
                "PAYMENT",
                saved.getId(),
                "Hoàn tiền giao dịch " + saved.getTransactionRef() + " cho đơn " + saved.getOrderCode() + detailReason,
                "status=" + previousStatus + ",amountVnd=" + saved.getAmountVnd(),
                "status=REFUNDED"
        );
        return saved;
    }

    @Transactional
    public SystemSettingsDto updateSettings(SystemSettingsDto dto) {
        return updateSettings(dto, null, null);
    }

    @Transactional
    public SystemSettingsDto updateSettings(SystemSettingsDto dto, String actorId, String actorEmail) {
        SystemSettingsEntity s = loadSettings();
        String before = "ttl=" + s.getReservationTtlMinutes()
                + ",freeShip=" + s.getFreeShippingThresholdVnd()
                + ",vnpay=" + s.isVnpayEnabled()
                + ",momo=" + s.isMomoEnabled()
                + ",cod=" + s.isCodEnabled();
        s.setReservationTtlMinutes(Math.max(1, Math.min(60, dto.getReservationTtlMinutes())));
        s.setFreeShippingThresholdVnd(Math.max(0L, dto.getFreeShippingThresholdVnd()));
        s.setVnpayEnabled(dto.isVnpayEnabled());
        s.setVnpayVerifyHmac(dto.isVnpayVerifyHmac());
        s.setMomoEnabled(dto.isMomoEnabled());
        s.setMomoVerifyHmac(dto.isMomoVerifyHmac());
        if (dto.getCodEnabled() != null) {
            s.setCodEnabled(dto.getCodEnabled());
        }
        if (dto.getVietqrEnabled() != null) {
            s.setVietqrEnabled(dto.getVietqrEnabled());
        }
        systemSettingsRepository.save(s);

        String after = "ttl=" + s.getReservationTtlMinutes()
                + ",freeShip=" + s.getFreeShippingThresholdVnd()
                + ",vnpay=" + s.isVnpayEnabled()
                + ",momo=" + s.isMomoEnabled()
                + ",cod=" + s.isCodEnabled()
                + ",vietqr=" + s.isVietqrEnabled();
        downstreamSettlementClient.recordAuditLog(
                actorId,
                actorEmail,
                "SETTINGS_UPDATED",
                "SETTINGS",
                SystemSettingsEntity.DEFAULT_ID,
                "Cập nhật cấu hình vận hành & cổng thanh toán hệ thống",
                before,
                after
        );
        return getSettings();
    }

    private void ensureProviderEnabled(SystemSettingsEntity settings, PaymentProvider provider) {
        boolean enabled = switch (provider) {
            case VNPAY -> settings.isVnpayEnabled();
            case MOMO -> settings.isMomoEnabled();
            case COD -> settings.isCodEnabled();
            case VIETQR -> settings.isVietqrEnabled();
        };
        if (!enabled) {
            throw new AppException(PaymentErrorCode.PAYMENT_PROVIDER_DISABLED);
        }
    }

    private void publishKafkaEvent(String eventType, String orderCode, String userId, long amountVnd) {
        PaymentKafkaEventPublisher publisher = kafkaPublisherProvider.getIfAvailable();
        if (publisher != null) {
            publisher.publishOrderEvent(eventType, orderCode, userId, amountVnd);
        }
    }

    private SystemSettingsEntity loadSettings() {
        return systemSettingsRepository.findById(SystemSettingsEntity.DEFAULT_ID)
                .orElseGet(() -> SystemSettingsEntity.builder().build());
    }
}

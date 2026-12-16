package com.roastrush.payment.application.service;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private static final int MAX_OUTBOX_ATTEMPTS = 10;

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SettlementOutboxRepository settlementOutboxRepository;
    private final SystemSettingsRepository systemSettingsRepository;
    private final HmacSignatureService hmacSignatureService;
    private final DownstreamSettlementClient downstreamSettlementClient;

    @Value("${app.payment.vietqr-bank-id:VCB}")
    private String vietqrBankId;

    @Value("${app.payment.vietqr-account-no:1029384756}")
    private String vietqrAccountNo;

    @Value("${app.payment.vietqr-account-name:CTCP CA PHE DAC SAN ROASTRUSH}")
    private String vietqrAccountName;

    @Value("${app.payment.return-url:http://localhost:5173/orders}")
    private String paymentReturnUrl;

    @Transactional
    public InitiatePaymentResponse initiatePayment(InitiatePaymentRequest request) {
        SystemSettingsEntity settings = loadSettings();
        ensureProviderEnabled(settings, request.getProvider());

        long authoritativeAmountVnd = request.getAmountVnd();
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
        }

        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String txRef = request.getProvider().name() + "-" + request.getOrderCode() + "-" + suffix;
        String idempotencyKey = StringUtils.hasText(request.getIdempotencyKey())
                ? request.getIdempotencyKey()
                : UUID.randomUUID().toString();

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

        String gatewayBase = request.getProvider() == PaymentProvider.VNPAY
                ? "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"
                : "https://test-payment.momo.vn/v2/gateway/pay";
        String encodedReturnUrl = URLEncoder.encode(paymentReturnUrl, StandardCharsets.UTF_8);
        String paymentUrl = gatewayBase + "?txnRef=" + txRef
                + "&amount=" + authoritativeAmountVnd
                + "&orderInfo=" + URLEncoder.encode(request.getOrderCode(), StandardCharsets.UTF_8)
                + "&returnUrl=" + encodedReturnUrl;

        String qrImageUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                vietqrBankId,
                vietqrAccountNo,
                authoritativeAmountVnd,
                URLEncoder.encode(request.getOrderCode(), StandardCharsets.UTF_8),
                URLEncoder.encode(vietqrAccountName, StandardCharsets.UTF_8)
        );
        Instant expiresAt = Instant.now().plus(settings.getReservationTtlMinutes(), ChronoUnit.MINUTES);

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
    public List<PaymentTransactionEntity> listTransactions() {
        return paymentTransactionRepository.findAll();
    }

    @Transactional(readOnly = true)
    public PublicSettingsDto getPublicSettings() {
        SystemSettingsEntity s = loadSettings();
        return PublicSettingsDto.builder()
                .reservationTtlMinutes(s.getReservationTtlMinutes())
                .freeShippingThresholdVnd(s.getFreeShippingThresholdVnd())
                .vnpayEnabled(s.isVnpayEnabled())
                .momoEnabled(s.isMomoEnabled())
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
                .build();
    }

    @Transactional
    public SystemSettingsDto updateSettings(SystemSettingsDto dto) {
        SystemSettingsEntity s = loadSettings();
        s.setReservationTtlMinutes(Math.max(1, Math.min(60, dto.getReservationTtlMinutes())));
        s.setFreeShippingThresholdVnd(Math.max(0L, dto.getFreeShippingThresholdVnd()));
        s.setVnpayEnabled(dto.isVnpayEnabled());
        s.setVnpayVerifyHmac(dto.isVnpayVerifyHmac());
        s.setMomoEnabled(dto.isMomoEnabled());
        s.setMomoVerifyHmac(dto.isMomoVerifyHmac());
        systemSettingsRepository.save(s);
        return getSettings();
    }

    private void ensureProviderEnabled(SystemSettingsEntity settings, PaymentProvider provider) {
        boolean enabled = provider == PaymentProvider.VNPAY
                ? settings.isVnpayEnabled()
                : settings.isMomoEnabled();
        if (!enabled) {
            throw new AppException(PaymentErrorCode.PAYMENT_PROVIDER_DISABLED);
        }
    }

    private SystemSettingsEntity loadSettings() {
        return systemSettingsRepository.findById(SystemSettingsEntity.DEFAULT_ID)
                .orElseGet(() -> SystemSettingsEntity.builder().build());
    }
}

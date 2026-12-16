package com.roastrush.payment.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.payment.application.dto.*;
import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import com.roastrush.payment.domain.entity.SystemSettingsEntity;
import com.roastrush.payment.domain.model.PaymentErrorCode;
import com.roastrush.payment.domain.model.PaymentProvider;
import com.roastrush.payment.domain.model.PaymentStatus;
import com.roastrush.payment.domain.repository.PaymentTransactionRepository;
import com.roastrush.payment.domain.repository.SystemSettingsRepository;
import com.roastrush.payment.infrastructure.client.DownstreamSettlementClient;
import com.roastrush.payment.infrastructure.crypto.HmacSignatureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SystemSettingsRepository systemSettingsRepository;
    private final HmacSignatureService hmacSignatureService;
    private final DownstreamSettlementClient downstreamSettlementClient;

    @Transactional(readOnly = true)
    public InitiatePaymentResponse initiatePayment(InitiatePaymentRequest request) {
        SystemSettingsEntity settings = loadSettings();
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String txRef = request.getProvider().name() + "-" + request.getOrderCode() + "-" + suffix;
        String idempotencyKey = StringUtils.hasText(request.getIdempotencyKey())
                ? request.getIdempotencyKey()
                : UUID.randomUUID().toString();

        String canonical = hmacSignatureService.buildCanonicalPayload(
                request.getOrderCode(), txRef, request.getAmountVnd()
        );
        String signature = hmacSignatureService.sign(request.getProvider(), canonical);
        String gatewayBase = request.getProvider() == PaymentProvider.VNPAY
                ? "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"
                : "https://test-payment.momo.vn/v2/gateway/pay";
        Instant expiresAt = Instant.now().plus(settings.getReservationTtlMinutes(), ChronoUnit.MINUTES);

        return InitiatePaymentResponse.builder()
                .transactionRef(txRef)
                .provider(request.getProvider())
                .paymentUrl(gatewayBase + "?txnRef=" + txRef + "&amount=" + request.getAmountVnd())
                .signature(signature)
                .idempotencyKey(idempotencyKey)
                .expiresAt(expiresAt.toString())
                .build();
    }

    @Transactional
    public PaymentWebhookResponse processWebhook(PaymentWebhookRequest request) {
        SystemSettingsEntity settings = loadSettings();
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

        Optional<PaymentTransactionEntity> existing = paymentTransactionRepository
                .findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.info("Idempotent webhook replay detected for key={}", request.getIdempotencyKey());
            return PaymentWebhookResponse.from(existing.get(), true);
        }

        PaymentTransactionEntity entity = PaymentTransactionEntity.builder()
                .id("tx-" + UUID.randomUUID().toString().substring(0, 8))
                .orderCode(request.getOrderCode())
                .transactionRef(request.getTransactionRef())
                .providerTransactionNo(request.getProviderTransactionNo())
                .provider(request.getProvider())
                .amountVnd(request.getAmountVnd())
                .status(PaymentStatus.SUCCESS)
                .idempotencyKey(request.getIdempotencyKey())
                .signatureVerified(shouldVerifyHmac)
                .processedAt(Instant.now())
                .build();

        try {
            PaymentTransactionEntity saved = paymentTransactionRepository.saveAndFlush(entity);
            downstreamSettlementClient.notifyOrderPaid(saved.getOrderCode());
            downstreamSettlementClient.notifyCustomerPurchase(request.getUserId(), saved.getAmountVnd());
            return PaymentWebhookResponse.from(saved, false);
        } catch (DataIntegrityViolationException ex) {
            PaymentTransactionEntity raced = paymentTransactionRepository
                    .findByIdempotencyKey(request.getIdempotencyKey())
                    .orElseThrow(() -> ex);
            return PaymentWebhookResponse.from(raced, true);
        }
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

    private SystemSettingsEntity loadSettings() {
        return systemSettingsRepository.findById(SystemSettingsEntity.DEFAULT_ID)
                .orElseGet(() -> SystemSettingsEntity.builder().build());
    }
}

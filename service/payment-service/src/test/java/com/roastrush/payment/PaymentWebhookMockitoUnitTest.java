package com.roastrush.payment;

import com.roastrush.common.exception.AppException;
import com.roastrush.payment.application.dto.InitiatePaymentRequest;
import com.roastrush.payment.application.dto.InitiatePaymentResponse;
import com.roastrush.payment.application.dto.PaymentWebhookRequest;
import com.roastrush.payment.application.dto.PaymentWebhookResponse;
import com.roastrush.payment.application.dto.VietQrWebhookRequest;
import com.roastrush.payment.application.service.PaymentWebhookService;
import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookMockitoUnitTest {

    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private SettlementOutboxRepository settlementOutboxRepository;
    @Mock private SystemSettingsRepository systemSettingsRepository;
    @Mock private HmacSignatureService hmacSignatureService;
    @Mock private VnPayGatewayHelper vnPayGatewayHelper;
    @Mock private DownstreamSettlementClient downstreamSettlementClient;
    @Mock private ObjectProvider<PaymentKafkaEventPublisher> kafkaPublisherProvider;

    @InjectMocks
    private PaymentWebhookService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "vietqrBankId", "VCB");
        ReflectionTestUtils.setField(service, "vietqrAccountNo", "1029384756");
        ReflectionTestUtils.setField(service, "vietqrAccountName", "ROASTRUSH");
        ReflectionTestUtils.setField(service, "vietqrWebhookToken", "test-vietqr-token");
        ReflectionTestUtils.setField(service, "paymentReturnUrl", "http://localhost:5173/orders");

        SystemSettingsEntity settings = SystemSettingsEntity.builder()
                .id(SystemSettingsEntity.DEFAULT_ID)
                .momoEnabled(true)
                .vnpayEnabled(true)
                .vietqrEnabled(true)
                .codEnabled(true)
                .momoVerifyHmac(true)
                .vnpayVerifyHmac(true)
                .reservationTtlMinutes(15)
                .build();
        lenient().when(systemSettingsRepository.findById(SystemSettingsEntity.DEFAULT_ID)).thenReturn(Optional.of(settings));
    }

    @Test
    @DisplayName("[REF-002] Refund on unpaid (INITIATED) transaction throws PAYMENT_CANNOT_REFUND")
    void refundInitiatedTransaction_throwsCannotRefund() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id("tx-1")
                .orderCode("RR-UNPAID")
                .provider(PaymentProvider.MOMO)
                .status(PaymentStatus.INITIATED)
                .amountVnd(250_000L)
                .build();
        when(paymentTransactionRepository.findById("tx-1")).thenReturn(Optional.of(tx));

        assertThatThrownBy(() -> service.refundTransaction("tx-1", "test", "adm-1", "admin@roastrush.vn"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_CANNOT_REFUND));

        verify(paymentTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("[REF-003] Duplicate refund on already REFUNDED transaction throws PAYMENT_CANNOT_REFUND")
    void refundAlreadyRefundedTransaction_throwsCannotRefund() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id("tx-2")
                .orderCode("RR-REFUNDED")
                .provider(PaymentProvider.VNPAY)
                .status(PaymentStatus.REFUNDED)
                .amountVnd(300_000L)
                .build();
        when(paymentTransactionRepository.findById("tx-2")).thenReturn(Optional.of(tx));

        assertThatThrownBy(() -> service.refundTransaction("tx-2", "duplicate", "adm-1", "admin@roastrush.vn"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_CANNOT_REFUND));

        verify(downstreamSettlementClient, never()).notifyOrderRefunded(any());
    }

    @Test
    @DisplayName("[PAY-009] Webhook with mismatched amount throws PAYMENT_AMOUNT_MISMATCH")
    void processWebhook_amountMismatch_throwsAmountMismatch() {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode("RR-AMT01")
                .transactionRef("MOMO-RR-AMT01-1")
                .provider(PaymentProvider.MOMO)
                .amountVnd(100_000L)
                .idempotencyKey("idem-amt-1")
                .signature("valid-sig")
                .build();
        when(hmacSignatureService.buildCanonicalPayload("RR-AMT01", "MOMO-RR-AMT01-1", 100_000L)).thenReturn("payload");
        when(hmacSignatureService.verify(PaymentProvider.MOMO, "payload", "valid-sig")).thenReturn(true);
        when(paymentTransactionRepository.findByIdempotencyKey("idem-amt-1")).thenReturn(Optional.empty());
        when(downstreamSettlementClient.fetchOrderForPayment("RR-AMT01"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-AMT01", "usr-1", "PENDING_PAYMENT", 250_000L)));

        assertThatThrownBy(() -> service.processWebhook(req))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH));

        verify(paymentTransactionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("[PAY-010] Webhook for non-existent order must be rejected")
    void processWebhook_nonExistentOrder_mustReject() {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode("RR-NOORDER")
                .transactionRef("MOMO-RR-NOORDER-1")
                .provider(PaymentProvider.MOMO)
                .amountVnd(250_000L)
                .idempotencyKey("idem-noorder-1")
                .signature("valid-sig")
                .build();
        when(hmacSignatureService.buildCanonicalPayload("RR-NOORDER", "MOMO-RR-NOORDER-1", 250_000L)).thenReturn("payload");
        when(hmacSignatureService.verify(PaymentProvider.MOMO, "payload", "valid-sig")).thenReturn(true);
        when(paymentTransactionRepository.findByIdempotencyKey("idem-noorder-1")).thenReturn(Optional.empty());
        when(downstreamSettlementClient.fetchOrderForPayment("RR-NOORDER")).thenReturn(Optional.empty());
        lenient().when(paymentTransactionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.processWebhook(req))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("[PAY-016] VietQR webhook with valid token and exact transferAmount succeeds")
    void processVietQrWebhook_validAmountAndToken_succeeds() {
        VietQrWebhookRequest req = new VietQrWebhookRequest();
        req.setId("vqr-1");
        req.setReferenceCode("FT20261217001");
        req.setContent("Thanh toan don RR-VQR01");
        req.setTransferAmount(250_000L);

        when(paymentTransactionRepository.findByIdempotencyKey("VIETQR-FT20261217001")).thenReturn(Optional.empty());
        when(downstreamSettlementClient.fetchOrderForPayment("RR-VQR01"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-VQR01", "usr-1", "PENDING_PAYMENT", 250_000L)));
        when(paymentTransactionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentWebhookResponse resp = service.processVietQrWebhook("Apikey test-vietqr-token", null, req);

        assertThat(resp.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(resp.getOrderCode()).isEqualTo("RR-VQR01");
        verify(settlementOutboxRepository, atLeastOnce()).save(any());
    }

    @Test
    @DisplayName("[PAY-017] VietQR webhook with underpaid transferAmount throws PAYMENT_AMOUNT_MISMATCH")
    void processVietQrWebhook_underpaidAmount_throwsAmountMismatch() {
        VietQrWebhookRequest req = new VietQrWebhookRequest();
        req.setId("vqr-2");
        req.setReferenceCode("FT20261217002");
        req.setContent("Thanh toan don RR-VQR02");
        req.setTransferAmount(249_999L);

        when(paymentTransactionRepository.findByIdempotencyKey("VIETQR-FT20261217002")).thenReturn(Optional.empty());
        when(downstreamSettlementClient.fetchOrderForPayment("RR-VQR02"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-VQR02", "usr-1", "PENDING_PAYMENT", 250_000L)));

        assertThatThrownBy(() -> service.processVietQrWebhook("Apikey test-vietqr-token", null, req))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH));

        verify(paymentTransactionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("[PAY-020] Same Idempotency-Key with different payload must be rejected")
    void initiatePayment_sameIdempotencyKeyDifferentPayload_mustReject() {
        PaymentTransactionEntity existing = PaymentTransactionEntity.builder()
                .id("tx-old")
                .orderCode("RR-OLD01")
                .transactionRef("MOMO-RR-OLD01-123")
                .provider(PaymentProvider.MOMO)
                .amountVnd(250_000L)
                .status(PaymentStatus.INITIATED)
                .idempotencyKey("same-key-1")
                .build();
        when(downstreamSettlementClient.fetchOrderForPayment("RR-NEW02"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-NEW02", "usr-1", "PENDING_PAYMENT", 300_000L)));
        when(paymentTransactionRepository.findByIdempotencyKey("same-key-1")).thenReturn(Optional.of(existing));

        InitiatePaymentRequest req = InitiatePaymentRequest.builder()
                .orderCode("RR-NEW02")
                .provider(PaymentProvider.MOMO)
                .amountVnd(300_000L)
                .userId("usr-1")
                .idempotencyKey("same-key-1")
                .build();

        assertThatThrownBy(() -> service.initiatePayment(req))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("[PAY-022] Two different Idempotency-Keys for same PENDING_PAYMENT order create separate INITIATED attempts")
    void initiatePayment_twoDifferentKeysForSamePendingOrder_createsTwoAttempts() {
        when(downstreamSettlementClient.fetchOrderForPayment("RR-RETRY1"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-RETRY1", "usr-1", "PENDING_PAYMENT", 200_000L)));
        when(paymentTransactionRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(paymentTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        InitiatePaymentResponse r1 = service.initiatePayment(InitiatePaymentRequest.builder()
                .orderCode("RR-RETRY1").provider(PaymentProvider.MOMO).amountVnd(200_000L).userId("usr-1").idempotencyKey("key-a").build());
        InitiatePaymentResponse r2 = service.initiatePayment(InitiatePaymentRequest.builder()
                .orderCode("RR-RETRY1").provider(PaymentProvider.MOMO).amountVnd(200_000L).userId("usr-1").idempotencyKey("key-b").build());

        assertThat(r1.getTransactionRef()).isNotEqualTo(r2.getTransactionRef());
        assertThat(r1.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(r2.getStatus()).isEqualTo(PaymentStatus.INITIATED);
    }

    @Test
    @DisplayName("[PAY-023] Second payment attempt with another method after order is PAID throws PAYMENT_ORDER_NOT_PAYABLE")
    void initiatePayment_secondMethodAfterOrderPaid_throwsOrderNotPayable() {
        when(downstreamSettlementClient.fetchOrderForPayment("RR-PAID1"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-PAID1", "usr-1", "PAID", 200_000L)));

        InitiatePaymentRequest req = InitiatePaymentRequest.builder()
                .orderCode("RR-PAID1")
                .provider(PaymentProvider.VNPAY)
                .amountVnd(200_000L)
                .userId("usr-1")
                .idempotencyKey("key-second-method")
                .build();

        assertThatThrownBy(() -> service.initiatePayment(req))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE));
    }

    @Test
    @DisplayName("[PAY-026] Valid MoMo IPN webhook with valid HMAC-SHA256 settles transaction and saves Outbox")
    void processWebhook_validMomoHmac_succeeds() {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode("RR-MOMO1")
                .transactionRef("MOMO-RR-MOMO1-1")
                .providerTransactionNo("MOMO-TX-999")
                .provider(PaymentProvider.MOMO)
                .amountVnd(250_000L)
                .idempotencyKey("idem-momo-1")
                .signature("valid-hmac")
                .userId("usr-1")
                .build();
        when(hmacSignatureService.buildCanonicalPayload("RR-MOMO1", "MOMO-RR-MOMO1-1", 250_000L)).thenReturn("canonical");
        when(hmacSignatureService.verify(PaymentProvider.MOMO, "canonical", "valid-hmac")).thenReturn(true);
        when(paymentTransactionRepository.findByIdempotencyKey("idem-momo-1")).thenReturn(Optional.empty());
        when(downstreamSettlementClient.fetchOrderForPayment("RR-MOMO1"))
                .thenReturn(Optional.of(new DownstreamSettlementClient.OrderSummary("RR-MOMO1", "usr-1", "PENDING_PAYMENT", 250_000L)));
        when(paymentTransactionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentWebhookResponse resp = service.processWebhook(req);

        assertThat(resp.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(resp.isIdempotentReplay()).isFalse();
        verify(settlementOutboxRepository, atLeastOnce()).save(any());
    }

    @Test
    @DisplayName("[REF-004] Refund transaction always refunds exact tx.amountVnd and marks REFUNDED (no over-refund API parameter)")
    void refundTransaction_refundsExactPaidAmountOnly() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id("tx-exact")
                .orderCode("RR-EXACT")
                .transactionRef("MOMO-RR-EXACT-1")
                .provider(PaymentProvider.MOMO)
                .status(PaymentStatus.SUCCESS)
                .amountVnd(250_000L)
                .build();
        when(paymentTransactionRepository.findById("tx-exact")).thenReturn(Optional.of(tx));
        when(paymentTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentTransactionEntity refunded = service.refundTransaction("tx-exact", "customer request", "adm-1", "admin@roastrush.vn");

        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refunded.getAmountVnd()).isEqualTo(250_000L);
    }
}

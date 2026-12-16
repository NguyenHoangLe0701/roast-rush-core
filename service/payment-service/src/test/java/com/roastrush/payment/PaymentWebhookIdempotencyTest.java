package com.roastrush.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.payment.application.dto.PaymentWebhookRequest;
import com.roastrush.payment.domain.model.PaymentProvider;
import com.roastrush.payment.domain.repository.PaymentTransactionRepository;
import com.roastrush.payment.domain.repository.SettlementOutboxRepository;
import com.roastrush.payment.infrastructure.crypto.HmacSignatureService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentWebhookIdempotencyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private HmacSignatureService hmacSignatureService;

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private SettlementOutboxRepository settlementOutboxRepository;

    @Test
    @DisplayName("1. Valid HMAC-SHA512 VNPay webhook settles payment & marks signatureVerified=true")
    void validVnPayWebhook_settlesPayment() throws Exception {
        String orderCode = "RR-PAY-1001";
        String txRef = "VNPAY-REF-1001";
        long amount = 890000L;
        String key = "idem-pay-1001";
        String canonical = hmacSignatureService.buildCanonicalPayload(orderCode, txRef, amount);
        String validSig = hmacSignatureService.sign(PaymentProvider.VNPAY, canonical);

        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode(orderCode)
                .transactionRef(txRef)
                .providerTransactionNo("14589001")
                .provider(PaymentProvider.VNPAY)
                .amountVnd(amount)
                .idempotencyKey(key)
                .signature(validSig)
                .build();

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.signatureVerified").value(true))
                .andExpect(jsonPath("$.data.idempotentReplay").value(false));

        assertThat(settlementOutboxRepository.findByOrderCode(orderCode)).hasSize(1);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/payments/status/{orderCode}", orderCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.amountVnd").value(amount));
    }

    @Test
    @DisplayName("2. Duplicate webhook with identical idempotencyKey returns replay=true & keeps DB row count=1")
    void duplicateWebhookWithSameIdempotencyKey_preventsDoubleSettlement() throws Exception {
        String orderCode = "RR-PAY-2002";
        String txRef = "VNPAY-REF-2002";
        long amount = 1360000L;
        String key = "idem-pay-2002-unique";
        String canonical = hmacSignatureService.buildCanonicalPayload(orderCode, txRef, amount);
        String validSig = hmacSignatureService.sign(PaymentProvider.VNPAY, canonical);

        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode(orderCode)
                .transactionRef(txRef)
                .providerTransactionNo("14589002")
                .provider(PaymentProvider.VNPAY)
                .amountVnd(amount)
                .idempotencyKey(key)
                .signature(validSig)
                .build();

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idempotentReplay").value(false));

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idempotentReplay").value(true));

        assertThat(paymentTransactionRepository.countByIdempotencyKey(key)).isEqualTo(1L);
    }

    @Test
    @DisplayName("3. Tampered HMAC-SHA512 signature is rejected with 401 PAYMENT_INVALID_SIGNATURE")
    void tamperedSignature_rejectedWithUnauthorized() throws Exception {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .orderCode("RR-PAY-3003")
                .transactionRef("VNPAY-REF-3003")
                .provider(PaymentProvider.VNPAY)
                .amountVnd(500000L)
                .idempotencyKey("idem-pay-3003")
                .signature("tampered-signature-hex")
                .build();

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_INVALID_SIGNATURE"));
    }

    @Test
    @DisplayName("4. Payment initiation returns QR/URL WITHOUT HMAC signature, rejects disabled provider & RBAC works")
    void initiatePaymentAndUpdateSettings_succeed() throws Exception {
        mockMvc.perform(post("/api/v1/payments/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderCode\":\"RR-INIT-01\",\"provider\":\"VNPAY\",\"amountVnd\":890000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionRef").isNotEmpty())
                .andExpect(jsonPath("$.data.paymentUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.qrImageUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.signature").doesNotExist());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/payments/status/RR-INIT-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INITIATED"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/settings/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.freeShippingThresholdVnd").isNumber())
                .andExpect(jsonPath("$.data.vnpayEnabled").isBoolean());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/settings")
                        .header("X-User-Role", "CUSTOMER")
                        .header("X-User-Email", "minhquan@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationTtlMinutes\":20,\"freeShippingThresholdVnd\":600000,\"vnpayEnabled\":true,\"vnpayVerifyHmac\":true,\"momoEnabled\":false,\"momoVerifyHmac\":true}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/settings")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationTtlMinutes\":20,\"freeShippingThresholdVnd\":600000,\"vnpayEnabled\":true,\"vnpayVerifyHmac\":true,\"momoEnabled\":false,\"momoVerifyHmac\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reservationTtlMinutes").value(20))
                .andExpect(jsonPath("$.data.momoEnabled").value(false));

        mockMvc.perform(post("/api/v1/payments/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderCode\":\"RR-INIT-02\",\"provider\":\"MOMO\",\"amountVnd\":450000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_PROVIDER_DISABLED"));

        // Restore momoEnabled = true so test order doesn't interfere with other runs
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/settings")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationTtlMinutes\":15,\"freeShippingThresholdVnd\":500000,\"vnpayEnabled\":true,\"vnpayVerifyHmac\":true,\"momoEnabled\":true,\"momoVerifyHmac\":true}"))
                .andExpect(status().isOk());
    }
}


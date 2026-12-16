package com.roastrush.payment.application.dto;

import com.roastrush.payment.domain.model.PaymentProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiatePaymentResponse {

    private String transactionRef;
    private PaymentProvider provider;
    private String paymentUrl;
    private String signature;
    private String idempotencyKey;
    private String expiresAt;
}


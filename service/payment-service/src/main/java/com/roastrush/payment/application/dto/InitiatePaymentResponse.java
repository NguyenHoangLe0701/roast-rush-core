package com.roastrush.payment.application.dto;

import com.roastrush.payment.domain.model.PaymentProvider;
import com.roastrush.payment.domain.model.PaymentStatus;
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
    private String qrImageUrl;
    private long amountVnd;
    private String bankName;
    private String accountNo;
    private String accountName;
    private String transferContent;
    private String idempotencyKey;
    private String expiresAt;
    private boolean codConfirmed;
    private PaymentStatus status;
}


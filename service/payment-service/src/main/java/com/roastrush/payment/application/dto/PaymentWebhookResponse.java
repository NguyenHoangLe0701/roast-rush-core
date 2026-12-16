package com.roastrush.payment.application.dto;

import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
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
public class PaymentWebhookResponse {

    private String transactionId;
    private String orderCode;
    private String transactionRef;
    private PaymentProvider provider;
    private long amountVnd;
    private PaymentStatus status;
    private String idempotencyKey;
    private boolean signatureVerified;
    private boolean idempotentReplay;
    private String processedAt;

    public static PaymentWebhookResponse from(PaymentTransactionEntity entity, boolean replay) {
        return PaymentWebhookResponse.builder()
                .transactionId(entity.getId())
                .orderCode(entity.getOrderCode())
                .transactionRef(entity.getTransactionRef())
                .provider(entity.getProvider())
                .amountVnd(entity.getAmountVnd())
                .status(entity.getStatus())
                .idempotencyKey(entity.getIdempotencyKey())
                .signatureVerified(entity.isSignatureVerified())
                .idempotentReplay(replay)
                .processedAt(entity.getProcessedAt() != null ? entity.getProcessedAt().toString() : null)
                .build();
    }
}


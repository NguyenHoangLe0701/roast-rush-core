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
public class PaymentStatusDto {
    private String orderCode;
    private String transactionRef;
    private PaymentProvider provider;
    private long amountVnd;
    private PaymentStatus status;
    private String processedAt;
}


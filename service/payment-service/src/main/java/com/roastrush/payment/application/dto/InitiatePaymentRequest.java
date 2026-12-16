package com.roastrush.payment.application.dto;

import com.roastrush.payment.domain.model.PaymentProvider;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiatePaymentRequest {

    @NotBlank
    private String orderCode;

    @NotNull
    private PaymentProvider provider;

    @Min(1000)
    private long amountVnd;

    private String idempotencyKey;

    private String returnUrl;

    private String userId;
}


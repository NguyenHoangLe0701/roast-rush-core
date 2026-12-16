package com.roastrush.payment.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VnPayReturnResultDto {

    private boolean verified;
    private boolean success;
    private String orderCode;
    private String transactionRef;
    private String providerTransactionNo;
    private String responseCode;
    private long amountVnd;
    private String message;
}


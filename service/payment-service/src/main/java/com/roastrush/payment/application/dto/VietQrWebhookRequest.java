package com.roastrush.payment.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload matching common Vietnamese VietQR bank-transfer webhook providers (SePay / Casso).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VietQrWebhookRequest {

    private String id;
    private String gateway;
    private String transactionDate;
    private String accountNumber;
    private String code;
    private String content;
    private String transferType;
    private long transferAmount;
    private String referenceCode;
    private String description;
}


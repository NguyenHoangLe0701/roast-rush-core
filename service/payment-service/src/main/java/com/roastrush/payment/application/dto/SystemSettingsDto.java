package com.roastrush.payment.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemSettingsDto {

    private int reservationTtlMinutes;
    private long freeShippingThresholdVnd;
    private boolean vnpayEnabled;
    private boolean vnpayVerifyHmac;
    private boolean momoEnabled;
    private boolean momoVerifyHmac;
    private Boolean codEnabled;
    private Boolean vietqrEnabled;
}


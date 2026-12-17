package com.roastrush.payment.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicSettingsDto {
    private int reservationTtlMinutes;
    private long freeShippingThresholdVnd;
    private boolean vnpayEnabled;
    private boolean momoEnabled;
    private boolean codEnabled;
    private boolean vietqrEnabled;
}


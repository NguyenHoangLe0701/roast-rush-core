package com.roastrush.auth.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderEmailNotificationRequest {

    @NotBlank
    private String userId;

    @NotBlank
    private String orderCode;

    private long amountVnd;

    @NotBlank
    private String eventType;
}


package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateVoucherResponse {

    private String code;
    private boolean valid;
    private long discountAmountVnd;
    private String description;
}


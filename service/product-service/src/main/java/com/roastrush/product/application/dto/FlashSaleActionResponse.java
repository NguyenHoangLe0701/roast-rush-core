package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashSaleActionResponse {

    private String flashSaleItemId;
    private int remainingStock;
    private int soldQuantity;
    private String status;
}


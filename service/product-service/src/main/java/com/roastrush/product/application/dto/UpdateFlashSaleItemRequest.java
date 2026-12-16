package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFlashSaleItemRequest {

    private Long salePriceVnd;
    private Integer maxPerCustomer;
    private Integer remainingStock;
}


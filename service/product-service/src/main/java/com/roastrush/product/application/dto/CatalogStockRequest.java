package com.roastrush.product.application.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CatalogStockRequest {
    private String skuId;
    private String skuCode;

    @Min(1)
    private int quantity;
}


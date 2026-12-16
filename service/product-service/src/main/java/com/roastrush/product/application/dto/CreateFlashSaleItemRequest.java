package com.roastrush.product.application.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFlashSaleItemRequest {

    @NotBlank
    private String productId;

    @Min(1000)
    private long salePriceVnd;

    @Min(1)
    private int totalAllocatedStock;

    @Min(1)
    private int maxPerCustomer;
}


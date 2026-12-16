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
public class CreateProductSkuRequest {

    @NotBlank
    private String skuCode;

    @Min(50)
    private int weightGrams;

    private String grindOption;

    @Min(1000)
    private long basePriceVnd;

    @Min(0)
    private int availableStock;
}


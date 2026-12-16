package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProductSkuRequest {

    private Integer weightGrams;
    private String grindOption;
    private Long basePriceVnd;
    private Integer availableStock;
    private Boolean active;
}


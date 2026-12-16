package com.roastrush.product.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingQuoteRequest {

    @NotEmpty
    @Valid
    private List<LineInput> items;

    private String voucherCode;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LineInput {
        private String skuId;
        private String skuCode;
        private String flashSaleItemId;
        private Integer weightGrams;

        @Min(1)
        private int quantity;
    }
}


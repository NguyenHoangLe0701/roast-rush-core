package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingQuoteResponse {

    private List<QuotedLine> items;
    private long subtotalAmountVnd;
    private long discountAmountVnd;
    private String appliedVoucherCode;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuotedLine {
        private String skuId;
        private String productId;
        private String productName;
        private String skuCode;
        private int weightGrams;
        private int quantity;
        private long unitPriceVnd;
        private long subtotalVnd;
        private String flashSaleItemId;
    }
}


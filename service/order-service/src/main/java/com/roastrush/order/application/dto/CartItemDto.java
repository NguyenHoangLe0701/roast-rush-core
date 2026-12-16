package com.roastrush.order.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.roastrush.order.domain.entity.UserCartItemEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartItemDto {

    private String skuId;
    private String productId;
    private String productName;
    private String skuCode;
    private String thumbnailUrl;
    private int weightGrams;
    private String grindOption;
    private int quantity;
    private long unitPriceVnd;
    @JsonProperty("isFlashSaleApplied")
    private boolean isFlashSaleApplied;
    private String flashSaleItemId;
    private long subtotalVnd;
    private int maxAllowedQuantity;

    public static CartItemDto from(UserCartItemEntity e) {
        return CartItemDto.builder()
                .skuId(e.getSkuId())
                .productId(e.getProductId())
                .productName(e.getProductName())
                .skuCode(e.getSkuCode())
                .thumbnailUrl(e.getThumbnailUrl())
                .weightGrams(e.getWeightGrams())
                .grindOption(e.getGrindOption())
                .quantity(e.getQuantity())
                .unitPriceVnd(e.getUnitPriceVnd())
                .isFlashSaleApplied(e.isFlashSaleApplied())
                .flashSaleItemId(e.getFlashSaleItemId())
                .subtotalVnd(e.getUnitPriceVnd() * e.getQuantity())
                .maxAllowedQuantity(e.getMaxAllowedQuantity())
                .build();
    }
}


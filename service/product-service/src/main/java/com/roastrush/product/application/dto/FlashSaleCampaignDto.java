package com.roastrush.product.application.dto;

import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Matches Frontend FlashSaleCampaign interface (domain.types.ts).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashSaleCampaignDto {

    private String id;
    private String title;
    private String bannerUrl;
    private String startTime;
    private String endTime;
    private String status;
    private String serverCurrentTime;
    private List<ItemDto> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemDto {
        private String id;
        private String campaignId;
        private String skuId;
        private String productName;
        private String skuCode;
        private String thumbnailUrl;
        private long originalPriceVnd;
        private long salePriceVnd;
        private int totalAllocatedStock;
        private int remainingStock;
        private int maxPerCustomer;

        public static ItemDto from(FlashSaleItemEntity e, String thumbnailUrl) {
            return ItemDto.builder()
                    .id(e.getId())
                    .campaignId(e.getCampaignId())
                    .skuId("sku-" + e.getProductId())
                    .productName(e.getProductName())
                    .skuCode(e.getSkuCode())
                    .thumbnailUrl(thumbnailUrl)
                    .originalPriceVnd(e.getOriginalPriceVnd())
                    .salePriceVnd(e.getSalePriceVnd())
                    .totalAllocatedStock(e.getTotalAllocatedStock())
                    .remainingStock(e.getRemainingStock())
                    .maxPerCustomer(e.getMaxPerCustomer())
                    .build();
        }
    }
}


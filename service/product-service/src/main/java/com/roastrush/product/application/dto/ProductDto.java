package com.roastrush.product.application.dto;

import com.roastrush.product.domain.entity.ProductEntity;
import com.roastrush.product.domain.entity.ProductSkuEntity;
import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.RoastLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Matches Frontend Product interface (domain.types.ts) with nested coffeeMetadata and skus[].
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDto {

    private String id;
    private String slug;
    private String name;
    private String shortDescription;
    private String storyMarkdown;
    private String thumbnailUrl;
    private List<String> galleryUrls;
    private CoffeeMetadataDto coffeeMetadata;
    private List<ProductSkuDto> skus;
    private String category;
    private String supplierName;
    private boolean active;
    private String createdAt;
    private String updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoffeeMetadataDto {
        private String originCountry;
        private String region;
        private String varietal;
        private String altitudeMasl;
        private RoastLevel roastLevel;
        private ProcessMethod processMethod;
        private double cuppingScore;
        private List<String> tastingNotes;
        private String roastDate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductSkuDto {
        private String id;
        private String productId;
        private String skuCode;
        private int weightGrams;
        private String grindOption;
        private long basePriceVnd;
        private int availableStock;
        private int reservedStock;
        private long version;
    }

    public static ProductDto from(ProductEntity entity) {
        return from(entity, List.of());
    }

    public static ProductDto from(ProductEntity entity, List<ProductSkuEntity> skuEntities) {
        List<String> notes = entity.getTastingNotesCsv() == null || entity.getTastingNotesCsv().isBlank()
                ? List.of("Jasmine", "Honey")
                : Arrays.stream(entity.getTastingNotesCsv().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        String createdIso = entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : Instant.now().toString();
        String updatedIso = entity.getUpdatedAt() != null ? entity.getUpdatedAt().toString() : Instant.now().toString();

        List<ProductSkuDto> skus = (skuEntities != null && !skuEntities.isEmpty())
                ? skuEntities.stream()
                        .map(sku -> ProductSkuDto.builder()
                                .id(sku.getId())
                                .productId(sku.getProductId())
                                .skuCode(sku.getSkuCode())
                                .weightGrams(sku.getWeightGrams())
                                .grindOption(sku.getGrindOption())
                                .basePriceVnd(sku.getBasePriceVnd())
                                .availableStock(sku.getAvailableStock())
                                .reservedStock(sku.getReservedStock())
                                .version(sku.getVersion() != null ? sku.getVersion() : 0L)
                                .build())
                        .toList()
                : List.of(ProductSkuDto.builder()
                        .id("sku-" + entity.getId())
                        .productId(entity.getId())
                        .skuCode(entity.getSkuCode())
                        .weightGrams(entity.getWeightGrams())
                        .grindOption("WHOLE_BEAN")
                        .basePriceVnd(entity.getBasePriceVnd())
                        .availableStock(entity.getAvailableStock())
                        .reservedStock(0)
                        .version(entity.getVersion() != null ? entity.getVersion() : 0L)
                        .build());

        return ProductDto.builder()
                .id(entity.getId())
                .slug(entity.getSlug())
                .name(entity.getName())
                .shortDescription(entity.getShortDescription())
                .storyMarkdown(entity.getShortDescription())
                .thumbnailUrl(entity.getThumbnailUrl())
                .galleryUrls(List.of(entity.getThumbnailUrl()))
                .coffeeMetadata(CoffeeMetadataDto.builder()
                        .originCountry(entity.getOriginCountry())
                        .region(entity.getRegion())
                        .varietal(entity.getVarietal())
                        .altitudeMasl(entity.getAltitudeMasl())
                        .roastLevel(entity.getRoastLevel())
                        .processMethod(entity.getProcessMethod())
                        .cuppingScore(entity.getCuppingScore())
                        .tastingNotes(notes)
                        .roastDate(createdIso)
                        .build())
                .skus(skus)
                .category(entity.getCategory() != null ? entity.getCategory() : "SINGLE_ORIGIN")
                .supplierName(entity.getSupplierName() != null ? entity.getSupplierName() : "RoastRush Micro-Roastery")
                .active(entity.isActive())
                .createdAt(createdIso)
                .updatedAt(updatedIso)
                .build();
    }
}


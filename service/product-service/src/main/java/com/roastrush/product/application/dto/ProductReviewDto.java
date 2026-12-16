package com.roastrush.product.application.dto;

import com.roastrush.product.domain.entity.ProductReviewEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductReviewDto {

    private String id;
    private String productId;
    private String productName;
    private String userId;
    private String authorName;
    private int rating;
    private String brewMethod;
    private String comment;
    private boolean verifiedPurchase;
    private String createdAt;

    public static ProductReviewDto from(ProductReviewEntity entity) {
        return from(entity, null);
    }

    public static ProductReviewDto from(ProductReviewEntity entity, String productName) {
        return ProductReviewDto.builder()
                .id(entity.getId())
                .productId(entity.getProductId())
                .productName(productName)
                .userId(entity.getUserId())
                .authorName(entity.getAuthorName())
                .rating(entity.getRating())
                .brewMethod(entity.getBrewMethod())
                .comment(entity.getComment())
                .verifiedPurchase(entity.isVerifiedPurchase())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : Instant.now().toString())
                .build();
    }
}


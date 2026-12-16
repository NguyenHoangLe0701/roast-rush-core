package com.roastrush.product.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "flash_sale_items")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FlashSaleItemEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "campaign_id", length = 64, nullable = false)
    private String campaignId;

    @Column(name = "product_id", length = 64, nullable = false)
    private String productId;

    @Column(name = "product_name", length = 200, nullable = false)
    private String productName;

    @Column(name = "sku_code", length = 80, nullable = false)
    private String skuCode;

    @Column(name = "original_price_vnd", nullable = false)
    private long originalPriceVnd;

    @Column(name = "sale_price_vnd", nullable = false)
    private long salePriceVnd;

    @Column(name = "total_allocated_stock", nullable = false)
    private int totalAllocatedStock;

    @Column(name = "remaining_stock", nullable = false)
    private int remainingStock;

    @Column(name = "sold_quantity", nullable = false)
    @Builder.Default
    private int soldQuantity = 0;

    @Column(name = "max_per_customer", nullable = false)
    @Builder.Default
    private int maxPerCustomer = 2;
}


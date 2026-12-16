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
@Table(name = "product_skus")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ProductSkuEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "product_id", length = 64, nullable = false)
    private String productId;

    @Column(name = "sku_code", length = 80, nullable = false, unique = true)
    private String skuCode;

    @Column(name = "weight_grams", nullable = false)
    @Builder.Default
    private int weightGrams = 250;

    @Column(name = "grind_option", length = 40, nullable = false)
    @Builder.Default
    private String grindOption = "WHOLE_BEAN";

    @Column(name = "base_price_vnd", nullable = false)
    private long basePriceVnd;

    @Column(name = "available_stock", nullable = false)
    private int availableStock;

    @Column(name = "reserved_stock", nullable = false)
    @Builder.Default
    private int reservedStock = 0;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;
}


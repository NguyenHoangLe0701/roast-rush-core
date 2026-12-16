package com.roastrush.order.domain.entity;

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
@Table(name = "order_items")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class OrderItemEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "order_id", length = 64, nullable = false)
    private String orderId;

    @Column(name = "sku_id", length = 64, nullable = false)
    private String skuId;

    @Column(name = "product_name", length = 200, nullable = false)
    private String productName;

    @Column(name = "sku_code", length = 80, nullable = false)
    private String skuCode;

    @Column(name = "weight_grams", nullable = false)
    @Builder.Default
    private int weightGrams = 250;

    @Column(name = "grind_option", length = 40, nullable = false)
    @Builder.Default
    private String grindOption = "WHOLE_BEAN";

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price_vnd", nullable = false)
    private long unitPriceVnd;

    @Column(name = "subtotal_vnd", nullable = false)
    private long subtotalVnd;

    @Column(name = "flash_sale_item_id", length = 64)
    private String flashSaleItemId;
}


package com.roastrush.product.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.RoastLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "products")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ProductEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "name", length = 200, nullable = false)
    private String name;

    @Column(name = "slug", length = 160, nullable = false, unique = true)
    private String slug;

    @Column(name = "origin_country", length = 100, nullable = false)
    private String originCountry;

    @Column(name = "region", length = 120, nullable = false)
    private String region;

    @Column(name = "varietal", length = 120, nullable = false)
    private String varietal;

    @Column(name = "altitude_masl", length = 60, nullable = false)
    private String altitudeMasl;

    @Column(name = "cupping_score", nullable = false)
    private double cuppingScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "roast_level", length = 30, nullable = false)
    private RoastLevel roastLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "process_method", length = 40, nullable = false)
    private ProcessMethod processMethod;

    @Column(name = "sku_code", length = 80, nullable = false, unique = true)
    private String skuCode;

    @Column(name = "weight_grams", nullable = false)
    @Builder.Default
    private int weightGrams = 250;

    @Column(name = "base_price_vnd", nullable = false)
    private long basePriceVnd;

    @Column(name = "available_stock", nullable = false)
    private int availableStock;

    @Column(name = "short_description", length = 500)
    @Builder.Default
    private String shortDescription = "Cà phê đặc sản rang mộc mới mỗi tuần chuẩn SCA 85+.";

    @Column(name = "thumbnail_url", length = 500)
    @Builder.Default
    private String thumbnailUrl = "https://images.unsplash.com/photo-1559056199-641a0ac8b55e?auto=format&fit=crop&w=900&q=85";

    @Column(name = "tasting_notes_csv", length = 300)
    @Builder.Default
    private String tastingNotesCsv = "Jasmine,Bergamot,Honey";

    @Column(name = "category", length = 60, nullable = false)
    @Builder.Default
    private String category = "SINGLE_ORIGIN";

    @Column(name = "supplier_name", length = 160)
    @Builder.Default
    private String supplierName = "RoastRush Micro-Roastery";

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;
}


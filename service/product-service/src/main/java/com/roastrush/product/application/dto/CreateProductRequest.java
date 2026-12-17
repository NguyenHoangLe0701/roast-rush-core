package com.roastrush.product.application.dto;

import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.RoastLevel;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProductRequest {

    @NotBlank
    private String name;
    @NotBlank
    private String originCountry;
    @NotBlank
    private String region;
    private String varietal;
    private String altitudeMasl;
    private double cuppingScore;
    private RoastLevel roastLevel;
    private ProcessMethod processMethod;
    @NotBlank
    private String skuCode;
    @Min(1000)
    private long basePriceVnd;
    @Min(0)
    private int availableStock;

    private String shortDescription;
    private String thumbnailUrl;
    private java.util.List<String> tastingNotes;
    private String category;
    private String supplierName;
}


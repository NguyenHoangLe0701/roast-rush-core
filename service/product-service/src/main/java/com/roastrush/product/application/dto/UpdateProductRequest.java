package com.roastrush.product.application.dto;

import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.RoastLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProductRequest {

    private String name;
    private String originCountry;
    private String region;
    private String varietal;
    private String altitudeMasl;
    private Double cuppingScore;
    private RoastLevel roastLevel;
    private ProcessMethod processMethod;
    private Long basePriceVnd;
    private Integer availableStock;
    private Boolean active;
    private String shortDescription;
    private String thumbnailUrl;
    private List<String> tastingNotes;
    private String category;
    private String supplierName;
}


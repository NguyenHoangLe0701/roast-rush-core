package com.roastrush.product.application.dto;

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
public class ReleaseFlashSaleRequest {

    @NotBlank
    private String flashSaleItemId;

    @NotBlank
    private String userId;

    @Min(1)
    private int quantity;
}


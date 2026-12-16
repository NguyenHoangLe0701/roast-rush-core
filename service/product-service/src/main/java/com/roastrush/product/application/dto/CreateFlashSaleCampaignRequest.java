package com.roastrush.product.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFlashSaleCampaignRequest {

    @NotBlank
    private String title;

    private String bannerUrl;

    @NotBlank
    private String startTime;

    @NotBlank
    private String endTime;

    private String status;
}


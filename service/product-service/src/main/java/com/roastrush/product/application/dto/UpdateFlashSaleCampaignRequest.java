package com.roastrush.product.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFlashSaleCampaignRequest {

    private String title;
    private String bannerUrl;
    private String startTime;
    private String endTime;
    private String status;
}


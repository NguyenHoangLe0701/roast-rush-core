package com.roastrush.order.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAnalyticsOverviewDto {

    private long totalRevenueVnd;
    private double revenueGrowthPercent;
    private int totalOrders;
    private int activeReservationsCount;
    private List<RevenuePoint> dailyRevenue;
    private List<OriginShare> originBreakdown;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenuePoint {
        private String label;
        private long amountVnd;
        private int percent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OriginShare {
        private String origin;
        private int revenueSharePercent;
        private long totalVnd;
    }
}


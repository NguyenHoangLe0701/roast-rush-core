package com.roastrush.order.application.service;

import com.roastrush.order.application.dto.AdminAnalyticsOverviewDto;
import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.OrderItemEntity;
import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.model.ReservationStatus;
import com.roastrush.order.domain.repository.OrderItemRepository;
import com.roastrush.order.domain.repository.OrderRepository;
import com.roastrush.order.domain.repository.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Revenue analytics computed from persisted orders (no hard-coded figures).
 * Recognized revenue = orders that were actually paid (PAID → DELIVERED).
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<OrderStatus> REVENUE_STATUSES = EnumSet.of(
            OrderStatus.PAID, OrderStatus.ROASTING_PACKING, OrderStatus.SHIPPING, OrderStatus.DELIVERED
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockReservationRepository reservationRepository;

    /** Bucket layout of an analytics window. */
    record Window(Instant start, Duration bucketLength, int bucketCount, List<String> labels) {
        Instant end() {
            return start.plus(bucketLength.multipliedBy(bucketCount));
        }

        Window previous() {
            return new Window(start.minus(bucketLength.multipliedBy(bucketCount)), bucketLength, bucketCount, labels);
        }
    }

    @Transactional(readOnly = true)
    public AdminAnalyticsOverviewDto getOverview(String range) {
        Window window = buildWindow(range, ZonedDateTime.now(ZONE));
        List<OrderEntity> recognized = orderRepository.findAll().stream()
                .filter(o -> REVENUE_STATUSES.contains(o.getStatus()))
                .toList();

        long[] buckets = bucketize(recognized, window);
        long currentTotal = sum(buckets);
        long previousTotal = sum(bucketize(recognized, window.previous()));

        long max = 0;
        for (long b : buckets) {
            max = Math.max(max, b);
        }
        List<AdminAnalyticsOverviewDto.RevenuePoint> points = new ArrayList<>();
        for (int i = 0; i < buckets.length; i++) {
            int percent = max == 0 ? 0 : (int) Math.round(buckets[i] * 100.0 / max);
            points.add(new AdminAnalyticsOverviewDto.RevenuePoint(window.labels().get(i), buckets[i], percent));
        }

        int activeHolds = reservationRepository.findByStatus(ReservationStatus.HOLDING).size();
        return AdminAnalyticsOverviewDto.builder()
                .totalRevenueVnd(currentTotal)
                .revenueGrowthPercent(growthPercent(currentTotal, previousTotal))
                .totalOrders((int) recognized.stream().filter(o -> inWindow(o, window)).count())
                .activeReservationsCount(activeHolds)
                .dailyRevenue(points)
                .originBreakdown(originBreakdown(recognized, window))
                .build();
    }

    static Window buildWindow(String range, ZonedDateTime now) {
        String r = range == null ? "7D" : range.trim().toUpperCase(Locale.ROOT);
        ZonedDateTime today = now.toLocalDate().atStartOfDay(ZONE);
        return switch (r) {
            case "TODAY" -> new Window(today.toInstant(), Duration.ofHours(4), 6,
                    List.of("00h", "04h", "08h", "12h", "16h", "20h"));
            case "30D" -> new Window(today.minusDays(29).toInstant(), Duration.ofMinutes(30L * 24 * 60 / 4), 4,
                    List.of("Tuần 1", "Tuần 2", "Tuần 3", "Tuần 4"));
            default -> {
                ZonedDateTime start = today.minusDays(6);
                List<String> labels = new ArrayList<>();
                for (int i = 0; i < 7; i++) {
                    labels.add(dayLabel(start.plusDays(i).getDayOfWeek()));
                }
                yield new Window(start.toInstant(), Duration.ofDays(1), 7, labels);
            }
        };
    }

    private static String dayLabel(DayOfWeek d) {
        return switch (d) {
            case MONDAY -> "T2";
            case TUESDAY -> "T3";
            case WEDNESDAY -> "T4";
            case THURSDAY -> "T5";
            case FRIDAY -> "T6";
            case SATURDAY -> "T7";
            case SUNDAY -> "CN";
        };
    }

    private static Instant eventTime(OrderEntity o) {
        return o.getPaidAt() != null ? o.getPaidAt() : o.getCreatedAt();
    }

    private static boolean inWindow(OrderEntity o, Window w) {
        Instant t = eventTime(o);
        return t != null && !t.isBefore(w.start()) && t.isBefore(w.end());
    }

    static long[] bucketize(List<OrderEntity> orders, Window w) {
        long[] buckets = new long[w.bucketCount()];
        for (OrderEntity o : orders) {
            if (!inWindow(o, w)) {
                continue;
            }
            long offset = Duration.between(w.start(), eventTime(o)).toMillis();
            int idx = (int) (offset / w.bucketLength().toMillis());
            if (idx >= 0 && idx < buckets.length) {
                buckets[idx] += o.getTotalPayableVnd();
            }
        }
        return buckets;
    }

    private static long sum(long[] values) {
        long total = 0;
        for (long v : values) {
            total += v;
        }
        return total;
    }

    /** Returns 0 when there is no previous-period revenue to compare with (avoids inventing growth). */
    static double growthPercent(long current, long previous) {
        if (previous <= 0) {
            return 0.0;
        }
        return Math.round((current - previous) * 1000.0 / previous) / 10.0;
    }

    private List<AdminAnalyticsOverviewDto.OriginShare> originBreakdown(List<OrderEntity> recognized, Window w) {
        Map<String, Long> byOrigin = new LinkedHashMap<>();
        for (OrderEntity o : recognized) {
            if (!inWindow(o, w)) {
                continue;
            }
            for (OrderItemEntity item : orderItemRepository.findByOrderId(o.getId())) {
                byOrigin.merge(originFromSkuCode(item.getSkuCode()), item.getSubtotalVnd(), Long::sum);
            }
        }
        long total = byOrigin.values().stream().mapToLong(Long::longValue).sum();
        if (total == 0) {
            return List.of();
        }
        return byOrigin.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .map(e -> new AdminAnalyticsOverviewDto.OriginShare(
                        e.getKey(), (int) Math.round(e.getValue() * 100.0 / total), e.getValue()))
                .toList();
    }

    static String originFromSkuCode(String skuCode) {
        String code = skuCode == null ? "" : skuCode.toUpperCase(Locale.ROOT);
        if (code.startsWith("PNM")) {
            return "Panama Boquete (Geisha)";
        }
        if (code.startsWith("ETH")) {
            return "Ethiopia Sidama (Anaerobic)";
        }
        if (code.startsWith("COL")) {
            return "Colombia Cauca";
        }
        if (code.startsWith("VNM") || code.startsWith("VN-")) {
            return "Vietnam Cầu Đất";
        }
        return "Khác";
    }
}


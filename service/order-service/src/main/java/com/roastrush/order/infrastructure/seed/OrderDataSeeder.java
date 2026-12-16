package com.roastrush.order.infrastructure.seed;

import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.OrderItemEntity;
import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.repository.OrderItemRepository;
import com.roastrush.order.domain.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Component
@Profile("!prod")
@RequiredArgsConstructor
public class OrderDataSeeder implements CommandLineRunner {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Override
    public void run(String... args) {
        if (orderRepository.count() > 0) {
            return;
        }

        Instant twoHoursAgo = Instant.now().minus(2, ChronoUnit.HOURS);
        Instant fiveHoursAgo = Instant.now().minus(5, ChronoUnit.HOURS);

        OrderEntity order1 = OrderEntity.builder()
                .id("ord-demo-1001")
                .orderCode("RR1118-8821")
                .userId("cus-01")
                .recipientName("Nguyễn Minh Quân")
                .recipientPhone("0908123456")
                .streetAddress("68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP.HCM")
                .subtotalAmountVnd(890000L)
                .shippingFeeVnd(0L)
                .discountAmountVnd(50000L)
                .totalPayableVnd(840000L)
                .status(OrderStatus.PAID)
                .paidAt(twoHoursAgo)
                .build();
        order1.setCreatedAt(twoHoursAgo);

        OrderEntity order2 = OrderEntity.builder()
                .id("ord-demo-1002")
                .orderCode("RR1118-7640")
                .userId("cus-03")
                .recipientName("Lê Thu Hà")
                .recipientPhone("0987654321")
                .streetAddress("45 Lý Thường Kiệt, Quận Hoàn Kiếm, Hà Nội")
                .subtotalAmountVnd(1360000L)
                .shippingFeeVnd(0L)
                .discountAmountVnd(0L)
                .totalPayableVnd(1360000L)
                .status(OrderStatus.ROASTING_PACKING)
                .paidAt(fiveHoursAgo)
                .build();
        order2.setCreatedAt(fiveHoursAgo);

        orderRepository.saveAll(List.of(order1, order2));

        orderItemRepository.saveAll(List.of(
                OrderItemEntity.builder()
                        .id("oi-demo-1")
                        .orderId(order1.getId())
                        .skuId("sku-prod-01")
                        .productName("Panama Boquete Hacienda Geisha (SCA 91.5)")
                        .skuCode("PNM-GEISHA-250G-WB")
                        .weightGrams(250)
                        .grindOption("WHOLE_BEAN")
                        .quantity(1)
                        .unitPriceVnd(890000L)
                        .subtotalVnd(890000L)
                        .flashSaleItemId("fs-item-01")
                        .build(),
                OrderItemEntity.builder()
                        .id("oi-demo-2")
                        .orderId(order2.getId())
                        .skuId("sku-prod-02")
                        .productName("Ethiopia Alo Village Anaerobic 96h (SCA 89.2)")
                        .skuCode("ETH-ALO-250G-WB")
                        .weightGrams(250)
                        .grindOption("POUR_OVER_V60")
                        .quantity(2)
                        .unitPriceVnd(680000L)
                        .subtotalVnd(1360000L)
                        .build()
        ));

        log.info("OrderDataSeeder initialized 2 demo specialty coffee orders.");
    }
}


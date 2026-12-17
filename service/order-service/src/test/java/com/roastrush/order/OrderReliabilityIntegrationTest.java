package com.roastrush.order;

import com.roastrush.common.event.OrderLifecycleEvent;
import com.roastrush.common.exception.AppException;
import com.roastrush.order.application.dto.CreateReservationOrderRequest;
import com.roastrush.order.application.dto.ReserveOrderResponse;
import com.roastrush.order.application.service.OrderReservationService;
import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.StockReservationEntity;
import com.roastrush.order.domain.model.OrderErrorCode;
import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.model.ReservationStatus;
import com.roastrush.order.domain.repository.OrderRepository;
import com.roastrush.order.domain.repository.StockReservationRepository;
import com.roastrush.order.infrastructure.client.ProductServiceClient;
import com.roastrush.order.infrastructure.messaging.OrderEventKafkaConsumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class OrderReliabilityIntegrationTest {

    @Autowired
    private OrderReservationService orderReservationService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StockReservationRepository reservationRepository;

    @MockitoBean
    private ProductServiceClient productServiceClient;

    private CreateReservationOrderRequest sampleFlashOrder(String voucherCode) {
        CreateReservationOrderRequest req = new CreateReservationOrderRequest();
        req.setUserId("usr-rel-1");
        req.setRecipientName("QA Reliability");
        req.setRecipientPhone("0908123456");
        req.setStreetAddress("123 Nguyen Hue");
        req.setSkuId("sku-rel-1");
        req.setSkuCode("SKU-REL-1");
        req.setProductName("Panama Geisha");
        req.setFlashSaleItemId("fs-rel-1");
        req.setQuantity(1);
        req.setTotalPayableVnd(250_000L);
        req.setVoucherCode(voucherCode);
        req.setPaymentMethod("MOMO");
        return req;
    }

    @Test
    @DisplayName("[REL-001] Order and stock deduction fail atomically when reserveFlashSaleStock throws")
    void createOrder_whenStockReservationFails_persistsNoOrderOrReservation() {
        long ordersBefore = orderRepository.count();
        long resBefore = reservationRepository.count();

        when(productServiceClient.isEnabled()).thenReturn(true);
        when(productServiceClient.quotePricing(any(), any())).thenReturn(Optional.empty());
        doThrow(new AppException(OrderErrorCode.ORDER_INVALID_STATE, "Out of stock"))
                .when(productServiceClient).reserveFlashSaleStock(anyString(), anyString(), anyInt());

        assertThatThrownBy(() -> orderReservationService.createOrderWithReservation(sampleFlashOrder(null)))
                .isInstanceOf(AppException.class);

        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(reservationRepository.count()).isEqualTo(resBefore);
    }

    @Test
    @DisplayName("[REL-002] Mid-transaction failure during voucher consumption rolls back order and reservation in DB")
    void createOrder_midTransactionFailure_rollsBackDb() {
        long ordersBefore = orderRepository.count();
        long resBefore = reservationRepository.count();

        when(productServiceClient.isEnabled()).thenReturn(true);
        when(productServiceClient.quotePricing(any(), anyString()))
                .thenReturn(Optional.of(new ProductServiceClient.PricingQuoteResult(List.of(), 250_000L, 50_000L, "ROAST50K")));
        when(productServiceClient.getFreeShippingThresholdVnd()).thenReturn(500_000L);
        doThrow(new RuntimeException("Simulated failure consuming voucher"))
                .when(productServiceClient).consumeVoucher("ROAST50K");

        assertThatThrownBy(() -> orderReservationService.createOrderWithReservation(sampleFlashOrder("ROAST50K")))
                .isInstanceOf(RuntimeException.class);

        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
        assertThat(reservationRepository.count()).isEqualTo(resBefore);
    }

    private void stubQuoteSuccess() {
        when(productServiceClient.isEnabled()).thenReturn(true);
        when(productServiceClient.quotePricing(any(), any())).thenReturn(Optional.of(
                new ProductServiceClient.PricingQuoteResult(
                        List.of(new ProductServiceClient.QuotedLine(
                                "sku-rel-1", "prod-rel-1", "Panama Geisha", "SKU-REL-1",
                                250, 1, 250_000L, 250_000L, "fs-rel-1"
                        )),
                        250_000L, 0L, null
                )
        ));
        when(productServiceClient.getFreeShippingThresholdVnd()).thenReturn(500_000L);
    }

    @Test
    @DisplayName("[FLASH-018] Duplicate overdue reservation sweep releases Flash Sale stock only once")
    void duplicateExpireSweep_releasesStockOnlyOnce() {
        stubQuoteSuccess();

        ReserveOrderResponse created = orderReservationService.createOrderWithReservation(sampleFlashOrder(null));
        StockReservationEntity res = reservationRepository.findByOrderCode(created.getOrderCode()).orElseThrow();
        res.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));
        reservationRepository.save(res);

        int firstSweep = orderReservationService.expireOverdueReservations();
        int secondSweep = orderReservationService.expireOverdueReservations();

        assertThat(firstSweep).isGreaterThanOrEqualTo(1);
        assertThat(secondSweep).isZero();
        verify(productServiceClient, times(1)).releaseFlashSaleStock("fs-rel-1", "usr-rel-1", 1);
    }

    @Test
    @DisplayName("[REL-006] Duplicate ORDER_REFUNDED Kafka consumer delivery is idempotent and releases stock only once")
    void duplicateKafkaRefundEvent_releasesStockOnlyOnce() {
        stubQuoteSuccess();

        ReserveOrderResponse created = orderReservationService.createOrderWithReservation(sampleFlashOrder(null));
        orderReservationService.markOrderPaid(created.getOrderCode());

        OrderEventKafkaConsumer consumer = new OrderEventKafkaConsumer(orderReservationService);
        OrderLifecycleEvent evt = OrderLifecycleEvent.builder()
                .eventId("evt-dup-1")
                .eventType("ORDER_REFUNDED")
                .orderCode(created.getOrderCode())
                .build();

        consumer.onOrderLifecycleEvent(evt);
        consumer.onOrderLifecycleEvent(evt);

        OrderEntity reloaded = orderRepository.findByOrderCode(created.getOrderCode()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        verify(productServiceClient, times(1)).releaseFlashSaleStock("fs-rel-1", "usr-rel-1", 1);
    }

    @Test
    @DisplayName("[FLASH-027] Race at expiry: after TTL sweep marks reservation EXPIRED, late markOrderPaid must reject")
    void raceAtExpiry_afterSweepExpires_latePaymentMustReject() {
        stubQuoteSuccess();

        ReserveOrderResponse created = orderReservationService.createOrderWithReservation(sampleFlashOrder(null));
        StockReservationEntity res = reservationRepository.findByOrderCode(created.getOrderCode()).orElseThrow();
        res.setExpiresAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        reservationRepository.save(res);

        orderReservationService.expireOverdueReservations();
        assertThat(reservationRepository.findByOrderCode(created.getOrderCode()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.EXPIRED);

        assertThatThrownBy(() -> orderReservationService.markOrderPaid(created.getOrderCode()))
                .isInstanceOf(AppException.class);
    }
}

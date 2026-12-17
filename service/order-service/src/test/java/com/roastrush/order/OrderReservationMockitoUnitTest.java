package com.roastrush.order;

import com.roastrush.common.exception.AppException;
import com.roastrush.order.application.dto.OrderDto;
import com.roastrush.order.application.dto.UpdateOrderCheckoutRequest;
import com.roastrush.order.application.service.AdminAuditLogService;
import com.roastrush.order.application.service.OrderReservationService;
import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.OrderItemEntity;
import com.roastrush.order.domain.entity.StockReservationEntity;
import com.roastrush.order.domain.model.OrderErrorCode;
import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.model.ReservationStatus;
import com.roastrush.order.domain.repository.OrderItemRepository;
import com.roastrush.order.domain.repository.OrderRepository;
import com.roastrush.order.domain.repository.StockReservationRepository;
import com.roastrush.order.infrastructure.client.ProductServiceClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderReservationMockitoUnitTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private StockReservationRepository reservationRepository;

    @Mock
    private ProductServiceClient productServiceClient;

    @Mock
    private AdminAuditLogService adminAuditLogService;

    @InjectMocks
    private OrderReservationService service;

    @Test
    @DisplayName("[FLASH-016] Manual release of HOLDING reservation marks RELEASED, releases stock, and cancels PENDING_PAYMENT order")
    void forceReleaseHoldingReservation_succeeds() {
        StockReservationEntity res = StockReservationEntity.builder()
                .id("res-1")
                .orderCode("RR-001")
                .userId("usr-1")
                .flashSaleItemId("fs-1")
                .quantity(2)
                .status(ReservationStatus.HOLDING)
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .build();
        OrderEntity order = OrderEntity.builder()
                .id("ord-1")
                .orderCode("RR-001")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.findByOrderCode("RR-001")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId("ord-1")).thenReturn(List.of());

        StockReservationEntity saved = service.forceReleaseReservation("res-1", "usr-1", "CUSTOMER");

        assertThat(saved.getStatus()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(productServiceClient).releaseFlashSaleStock("fs-1", "usr-1", 2);
    }

    @Test
    @DisplayName("[FLASH-017] Releasing an already RELEASED reservation a second time throws RESERVATION_ALREADY_FINALIZED")
    void forceReleaseAlreadyReleased_throwsFinalized() {
        StockReservationEntity res = StockReservationEntity.builder()
                .id("res-2")
                .orderCode("RR-002")
                .userId("usr-1")
                .flashSaleItemId("fs-1")
                .quantity(1)
                .status(ReservationStatus.RELEASED)
                .build();
        when(reservationRepository.findById("res-2")).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> service.forceReleaseReservation("res-2", "usr-1", "CUSTOMER"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(OrderErrorCode.RESERVATION_ALREADY_FINALIZED));

        verify(productServiceClient, never()).releaseFlashSaleStock(anyString(), anyString(), any(Integer.class));
    }

    @Test
    @DisplayName("[FLASH-026] Reject release of reservation that is already CONFIRMED")
    void forceReleaseConfirmedReservation_throwsFinalized() {
        StockReservationEntity res = StockReservationEntity.builder()
                .id("res-3")
                .orderCode("RR-003")
                .userId("usr-1")
                .flashSaleItemId("fs-1")
                .quantity(1)
                .status(ReservationStatus.CONFIRMED)
                .build();
        when(reservationRepository.findById("res-3")).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> service.forceReleaseReservation("res-3", "usr-1", "CUSTOMER"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(OrderErrorCode.RESERVATION_ALREADY_FINALIZED));
    }

    @Test
    @DisplayName("[ORD-010] Reject customer cancellation when order is SHIPPING or DELIVERED")
    void cancelOrderWhenShippingOrDelivered_throwsCannotCancel() {
        OrderEntity shipping = OrderEntity.builder()
                .id("ord-ship")
                .orderCode("RR-SHIP")
                .userId("usr-1")
                .status(OrderStatus.SHIPPING)
                .build();
        OrderEntity delivered = OrderEntity.builder()
                .id("ord-deliv")
                .orderCode("RR-DELIV")
                .userId("usr-1")
                .status(OrderStatus.DELIVERED)
                .build();

        when(orderRepository.findByOrderCode("RR-SHIP")).thenReturn(Optional.of(shipping));
        when(orderRepository.findByOrderCode("RR-DELIV")).thenReturn(Optional.of(delivered));

        assertThatThrownBy(() -> service.cancelOrderByCustomer("RR-SHIP", "usr-1", "CUSTOMER"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(OrderErrorCode.ORDER_CANNOT_CANCEL));

        assertThatThrownBy(() -> service.cancelOrderByCustomer("RR-DELIV", "usr-1", "CUSTOMER"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(OrderErrorCode.ORDER_CANNOT_CANCEL));
    }

    @Test
    @DisplayName("[PAY-003] Order total payable calculates subtotal + shippingFee - discount accurately")
    void updateCheckoutDetails_computesTotalPayableAccurately() {
        OrderEntity order = OrderEntity.builder()
                .id("ord-pay3")
                .orderCode("RR-PAY3")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        OrderItemEntity item = OrderItemEntity.builder()
                .id("item-1")
                .orderId("ord-pay3")
                .skuId("sku-1")
                .skuCode("SKU-1")
                .weightGrams(250)
                .quantity(2)
                .unitPriceVnd(120_000L)
                .subtotalVnd(240_000L)
                .build();
        UpdateOrderCheckoutRequest req = new UpdateOrderCheckoutRequest();
        req.setRecipientName("Nguyen Van A");
        req.setRecipientPhone("0908123456");
        req.setStreetAddress("123 Le Loi");
        req.setVoucherCode("ROAST50K");

        when(orderRepository.findByOrderCode("RR-PAY3")).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId("ord-pay3")).thenReturn(List.of(item));
        when(productServiceClient.isEnabled()).thenReturn(true);
        when(productServiceClient.quotePricing(any(), anyString()))
                .thenReturn(Optional.of(new ProductServiceClient.PricingQuoteResult(List.of(), 240_000L, 50_000L, "ROAST50K")));
        when(productServiceClient.getFreeShippingThresholdVnd()).thenReturn(500_000L);
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OrderDto dto = service.updateOrderCheckoutDetails("RR-PAY3", "usr-1", "CUSTOMER", req);

        // subtotal 240,000 + shipping 30,000 - discount 50,000 = 220,000
        assertThat(dto.getSubtotalAmountVnd()).isEqualTo(240_000L);
        assertThat(dto.getShippingFeeVnd()).isEqualTo(30_000L);
        assertThat(dto.getDiscountAmountVnd()).isEqualTo(50_000L);
        assertThat(dto.getTotalPayableVnd()).isEqualTo(220_000L);
    }

    @Test
    @DisplayName("[PAY-002] COD checkout with EXPIRED reservation must be rejected")
    void confirmCodOrderWithExpiredReservation_mustReject() {
        OrderEntity order = OrderEntity.builder()
                .id("ord-cod-exp")
                .orderCode("RR-COD-EXP")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        StockReservationEntity expiredRes = StockReservationEntity.builder()
                .id("res-exp")
                .orderCode("RR-COD-EXP")
                .userId("usr-1")
                .status(ReservationStatus.EXPIRED)
                .expiresAt(Instant.now().minus(5, ChronoUnit.MINUTES))
                .build();

        when(orderRepository.findByOrderCode("RR-COD-EXP")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId("ord-cod-exp")).thenReturn(List.of());

        assertThatThrownBy(() -> service.confirmCodOrder("RR-COD-EXP"))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("[ORD-011] Reject illegal state jump from PENDING_PAYMENT directly to DELIVERED")
    void updateOrderStatus_illegalJumpPendingToDelivered_mustReject() {
        OrderEntity order = OrderEntity.builder()
                .id("ord-jump")
                .orderCode("RR-JUMP")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        when(orderRepository.findByOrderCode("RR-JUMP")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId("ord-jump")).thenReturn(List.of());

        assertThatThrownBy(() -> service.updateOrderStatus("RR-JUMP", OrderStatus.DELIVERED))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("[FLASH-014] Payment at minute 14:59 while reservation is still HOLDING succeeds and confirms reservation")
    void markOrderPaid_atMinute1459Holding_succeedsAndConfirms() {
        OrderEntity order = OrderEntity.builder()
                .id("ord-1459")
                .orderCode("RR-1459")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        StockReservationEntity holdingRes = StockReservationEntity.builder()
                .id("res-1459")
                .orderCode("RR-1459")
                .userId("usr-1")
                .status(ReservationStatus.HOLDING)
                .expiresAt(Instant.now().plus(1, ChronoUnit.SECONDS))
                .build();

        when(orderRepository.findByOrderCode("RR-1459")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findByOrderCode("RR-1459")).thenReturn(Optional.of(holdingRes));
        when(orderItemRepository.findByOrderId("ord-1459")).thenReturn(List.of());

        OrderDto dto = service.markOrderPaid("RR-1459");

        assertThat(dto.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(holdingRes.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("[FLASH-015] Payment after reservation is EXPIRED must be rejected")
    void markOrderPaid_whenReservationExpired_mustReject() {
        OrderEntity order = OrderEntity.builder()
                .id("ord-late")
                .orderCode("RR-LATE")
                .userId("usr-1")
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        StockReservationEntity expiredRes = StockReservationEntity.builder()
                .id("res-late")
                .orderCode("RR-LATE")
                .userId("usr-1")
                .status(ReservationStatus.EXPIRED)
                .expiresAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build();

        when(orderRepository.findByOrderCode("RR-LATE")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findByOrderCode("RR-LATE")).thenReturn(Optional.of(expiredRes));
        when(orderItemRepository.findByOrderId("ord-late")).thenReturn(List.of());

        assertThatThrownBy(() -> service.markOrderPaid("RR-LATE"))
                .isInstanceOf(AppException.class);
    }
}

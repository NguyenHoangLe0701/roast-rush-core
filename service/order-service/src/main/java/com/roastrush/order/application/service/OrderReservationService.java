package com.roastrush.order.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.order.application.dto.CreateReservationOrderRequest;
import com.roastrush.order.application.dto.OrderDto;
import com.roastrush.order.application.dto.ReserveOrderResponse;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReservationService {

    private static final int DEFAULT_TTL_MINUTES = 15;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockReservationRepository reservationRepository;
    private final ProductServiceClient productServiceClient;

    @Transactional
    public ReserveOrderResponse createOrderWithReservation(CreateReservationOrderRequest request) {
        int ttl = request.getTtlMinutes() != null && request.getTtlMinutes() > 0
                ? request.getTtlMinutes()
                : DEFAULT_TTL_MINUTES;

        if (StringUtils.hasText(request.getFlashSaleItemId())) {
            productServiceClient.reserveFlashSaleStock(
                    request.getFlashSaleItemId(),
                    request.getUserId(),
                    request.getQuantity()
            );
        }

        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String orderCode = "RR-" + suffix;
        String orderId = "ord-" + UUID.randomUUID().toString().substring(0, 8);
        String reservationId = "res-" + UUID.randomUUID().toString().substring(0, 8);
        String reservationToken = "RSV-TOKEN-" + suffix;
        Instant expiresAt = Instant.now().plus(ttl, ChronoUnit.MINUTES);

        OrderEntity order = OrderEntity.builder()
                .id(orderId)
                .orderCode(orderCode)
                .userId(request.getUserId())
                .recipientName(request.getRecipientName().trim())
                .recipientPhone(request.getRecipientPhone().trim())
                .streetAddress(request.getStreetAddress().trim())
                .province(request.getProvince())
                .district(request.getDistrict())
                .ward(request.getWard())
                .deliveryNote(request.getDeliveryNote())
                .subtotalAmountVnd(request.getSubtotalAmountVnd() != null
                        ? request.getSubtotalAmountVnd()
                        : request.getTotalPayableVnd())
                .shippingFeeVnd(request.getShippingFeeVnd() != null ? request.getShippingFeeVnd() : 0L)
                .discountAmountVnd(request.getDiscountAmountVnd() != null ? request.getDiscountAmountVnd() : 0L)
                .totalPayableVnd(request.getTotalPayableVnd())
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        orderRepository.save(order);

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            List<OrderItemEntity> lineItems = request.getItems().stream()
                    .map(item -> OrderItemEntity.builder()
                            .id("oi-" + UUID.randomUUID().toString().substring(0, 8))
                            .orderId(orderId)
                            .skuId(item.getSkuId())
                            .productName(StringUtils.hasText(item.getProductName())
                                    ? item.getProductName()
                                    : "RoastRush Specialty Micro-lot")
                            .skuCode(StringUtils.hasText(item.getSkuCode()) ? item.getSkuCode() : item.getSkuId())
                            .weightGrams(item.getWeightGrams() != null && item.getWeightGrams() > 0
                                    ? item.getWeightGrams()
                                    : 250)
                            .grindOption(StringUtils.hasText(item.getGrindOption())
                                    ? item.getGrindOption()
                                    : "WHOLE_BEAN")
                            .quantity(Math.max(1, item.getQuantity()))
                            .unitPriceVnd(item.getUnitPriceVnd())
                            .subtotalVnd(item.getSubtotalVnd())
                            .flashSaleItemId(item.getFlashSaleItemId())
                            .build())
                    .toList();
            orderItemRepository.saveAll(lineItems);
        } else {
            long unitPrice = request.getQuantity() > 0
                    ? request.getTotalPayableVnd() / request.getQuantity()
                    : request.getTotalPayableVnd();
            orderItemRepository.save(OrderItemEntity.builder()
                    .id("oi-" + UUID.randomUUID().toString().substring(0, 8))
                    .orderId(orderId)
                    .skuId(request.getSkuId())
                    .productName(StringUtils.hasText(request.getProductName())
                            ? request.getProductName()
                            : "RoastRush Specialty Micro-lot")
                    .skuCode(StringUtils.hasText(request.getSkuCode()) ? request.getSkuCode() : request.getSkuId())
                    .weightGrams(250)
                    .grindOption("WHOLE_BEAN")
                    .quantity(request.getQuantity())
                    .unitPriceVnd(unitPrice)
                    .subtotalVnd(request.getTotalPayableVnd())
                    .flashSaleItemId(request.getFlashSaleItemId())
                    .build());
        }

        StockReservationEntity reservation = StockReservationEntity.builder()
                .id(reservationId)
                .reservationToken(reservationToken)
                .orderCode(orderCode)
                .skuId(request.getSkuId())
                .flashSaleItemId(request.getFlashSaleItemId())
                .userId(request.getUserId())
                .quantity(request.getQuantity())
                .status(ReservationStatus.HOLDING)
                .expiresAt(expiresAt)
                .build();
        reservationRepository.save(reservation);

        return ReserveOrderResponse.builder()
                .orderCode(orderCode)
                .reservationId(reservationId)
                .reservationToken(reservationToken)
                .orderStatus(OrderStatus.PENDING_PAYMENT)
                .reservationStatus(ReservationStatus.HOLDING)
                .expiresAt(expiresAt.toString())
                .build();
    }

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public int expireOverdueReservations() {
        List<StockReservationEntity> overdue = reservationRepository
                .findByStatusAndExpiresAtBefore(ReservationStatus.HOLDING, Instant.now());

        for (StockReservationEntity res : overdue) {
            res.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(res);

            if (StringUtils.hasText(res.getFlashSaleItemId())) {
                productServiceClient.releaseFlashSaleStock(
                        res.getFlashSaleItemId(),
                        res.getUserId(),
                        res.getQuantity()
                );
            }

            orderRepository.findByOrderCode(res.getOrderCode()).ifPresent(order -> {
                if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                    order.setStatus(OrderStatus.EXPIRED);
                    orderRepository.save(order);
                }
            });
        }

        if (!overdue.isEmpty()) {
            log.info("Expired {} overdue 15-minute stock reservations.", overdue.size());
        }
        return overdue.size();
    }

    @Transactional
    public StockReservationEntity forceReleaseReservation(String reservationId) {
        StockReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new AppException(OrderErrorCode.RESERVATION_NOT_FOUND));

        if (reservation.getStatus() != ReservationStatus.HOLDING) {
            throw new AppException(OrderErrorCode.RESERVATION_ALREADY_FINALIZED);
        }

        reservation.setStatus(ReservationStatus.RELEASED);
        StockReservationEntity saved = reservationRepository.save(reservation);

        if (StringUtils.hasText(reservation.getFlashSaleItemId())) {
            productServiceClient.releaseFlashSaleStock(
                    reservation.getFlashSaleItemId(),
                    reservation.getUserId(),
                    reservation.getQuantity()
            );
        }

        orderRepository.findByOrderCode(reservation.getOrderCode()).ifPresent(order -> {
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
            }
        });
        return saved;
    }

    @Transactional
    public OrderDto markOrderPaid(String orderCode) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(Instant.now());
        OrderEntity saved = orderRepository.save(order);

        reservationRepository.findByOrderCode(orderCode).ifPresent(res -> {
            if (res.getStatus() == ReservationStatus.HOLDING) {
                res.setStatus(ReservationStatus.CONFIRMED);
                reservationRepository.save(res);
            }
        });

        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional(readOnly = true)
    public List<StockReservationEntity> listActiveReservations() {
        return reservationRepository.findByStatus(ReservationStatus.HOLDING);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(o -> OrderDto.from(o, orderItemRepository.findByOrderId(o.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listOrdersByUser(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(o -> OrderDto.from(o, orderItemRepository.findByOrderId(o.getId())))
                .toList();
    }

    @Transactional
    public OrderDto cancelOrderByCustomer(String orderCode) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        order.setStatus(OrderStatus.CANCELLED);
        OrderEntity saved = orderRepository.save(order);

        reservationRepository.findByOrderCode(orderCode).ifPresent(res -> {
            if (res.getStatus() == ReservationStatus.HOLDING) {
                res.setStatus(ReservationStatus.RELEASED);
                reservationRepository.save(res);
                if (StringUtils.hasText(res.getFlashSaleItemId())) {
                    productServiceClient.releaseFlashSaleStock(
                            res.getFlashSaleItemId(),
                            res.getUserId(),
                            res.getQuantity()
                    );
                }
            }
        });

        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional
    public OrderDto updateOrderStatus(String orderCode, OrderStatus status) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));
        order.setStatus(status);
        OrderEntity saved = orderRepository.save(order);
        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional
    public int bulkUpdateStatus(List<String> orderCodes, OrderStatus status) {
        List<OrderEntity> orders = orderRepository.findByOrderCodeIn(orderCodes);
        orders.forEach(o -> o.setStatus(status));
        orderRepository.saveAll(orders);
        return orders.size();
    }
}

package com.roastrush.order.application.service;

import com.roastrush.common.dto.PageResponse;
import com.roastrush.common.exception.AppException;
import com.roastrush.order.application.dto.CreateReservationOrderRequest;
import com.roastrush.order.application.dto.OrderDto;
import com.roastrush.order.application.dto.ReserveOrderResponse;
import com.roastrush.order.application.dto.UpdateOrderCheckoutRequest;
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
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReservationService {

    private static final int DEFAULT_TTL_MINUTES = 15;
    private static final long STANDARD_SHIPPING_FEE_VND = 30_000L;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockReservationRepository reservationRepository;
    private final ProductServiceClient productServiceClient;
    private final AdminAuditLogService adminAuditLogService;

    @Transactional
    public ReserveOrderResponse createOrderWithReservation(CreateReservationOrderRequest request) {
        int ttl = request.getTtlMinutes() != null && request.getTtlMinutes() > 0
                ? request.getTtlMinutes()
                : DEFAULT_TTL_MINUTES;

        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String orderCode = "RR-" + suffix;
        String orderId = "ord-" + UUID.randomUUID().toString().substring(0, 8);
        String reservationId = "res-" + UUID.randomUUID().toString().substring(0, 8);
        String reservationToken = "RSV-TOKEN-" + suffix;
        Instant expiresAt = Instant.now().plus(ttl, ChronoUnit.MINUTES);

        List<OrderItemEntity> lineItems = buildAuthoritativeItemsAndReserveStock(
                orderId,
                request.getUserId(),
                request.getItems(),
                request.getSkuId(),
                request.getProductName(),
                request.getSkuCode(),
                request.getQuantity(),
                request.getTotalPayableVnd(),
                request.getFlashSaleItemId(),
                request.getVoucherCode(),
                true
        );

        PricingTotals totals = computePricingTotals(lineItems, request.getVoucherCode(), request.getDiscountAmountVnd());
        if (StringUtils.hasText(request.getVoucherCode()) && totals.discount() > 0) {
            productServiceClient.consumeVoucher(request.getVoucherCode());
        }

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
                .subtotalAmountVnd(totals.subtotal())
                .shippingFeeVnd(totals.shippingFee())
                .discountAmountVnd(totals.discount())
                .totalPayableVnd(totals.totalPayable())
                .paymentMethod(normalizePaymentMethod(request.getPaymentMethod()))
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
        orderRepository.save(order);
        orderItemRepository.saveAll(lineItems);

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
                .totalPayableVnd(totals.totalPayable())
                .build();
    }

    @Transactional
    public OrderDto updateOrderCheckoutDetails(
            String orderCode,
            String actorUserId,
            String actorRole,
            UpdateOrderCheckoutRequest request
    ) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        enforceOwnership(order.getUserId(), actorUserId, actorRole);

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new AppException(OrderErrorCode.ORDER_INVALID_STATE);
        }

        order.setRecipientName(request.getRecipientName().trim());
        order.setRecipientPhone(request.getRecipientPhone().trim());
        order.setStreetAddress(request.getStreetAddress().trim());
        order.setProvince(request.getProvince());
        order.setDistrict(request.getDistrict());
        order.setWard(request.getWard());
        order.setDeliveryNote(request.getDeliveryNote());
        if (StringUtils.hasText(request.getPaymentMethod())) {
            order.setPaymentMethod(normalizePaymentMethod(request.getPaymentMethod()));
        }

        List<OrderItemEntity> existingItems = orderItemRepository.findByOrderId(order.getId());
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            // Release previously reserved non-Flash-Sale catalog items before re-reserving updated cart lines
            for (OrderItemEntity oldItem : existingItems) {
                if (!StringUtils.hasText(oldItem.getFlashSaleItemId())) {
                    productServiceClient.releaseCatalogStock(oldItem.getSkuId(), oldItem.getSkuCode(), oldItem.getQuantity());
                }
            }
            orderItemRepository.deleteAll(existingItems);
            orderItemRepository.flush();

            // Do not re-reserve Flash Sale items already held by this order's active reservation
            List<OrderItemEntity> updatedItems = buildAuthoritativeItemsAndReserveStock(
                    order.getId(),
                    order.getUserId(),
                    request.getItems(),
                    request.getItems().get(0).getSkuId(),
                    request.getItems().get(0).getProductName(),
                    request.getItems().get(0).getSkuCode(),
                    request.getItems().get(0).getQuantity(),
                    0L,
                    null,
                    request.getVoucherCode(),
                    false
            );
            orderItemRepository.saveAll(updatedItems);
            existingItems = updatedItems;
        }

        PricingTotals totals = computePricingTotals(existingItems, request.getVoucherCode(), 0L);
        order.setSubtotalAmountVnd(totals.subtotal());
        order.setShippingFeeVnd(totals.shippingFee());
        order.setDiscountAmountVnd(totals.discount());
        order.setTotalPayableVnd(totals.totalPayable());
        OrderEntity saved = orderRepository.save(order);
        return OrderDto.from(saved, existingItems);
    }

    @Transactional(readOnly = true)
    public OrderDto trackPublicOrder(String orderCode, String phone) {
        if (!StringUtils.hasText(orderCode) || !StringUtils.hasText(phone)) {
            throw new AppException(OrderErrorCode.ORDER_NOT_FOUND);
        }
        String normalizedCode = orderCode.trim().toUpperCase(Locale.ROOT);
        String normalizedInputPhone = normalizePhone(phone);
        OrderEntity order = orderRepository.findByOrderCode(normalizedCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));
        if (!normalizedInputPhone.equals(normalizePhone(order.getRecipientPhone()))) {
            throw new AppException(OrderErrorCode.ORDER_NOT_FOUND);
        }
        return OrderDto.from(order, orderItemRepository.findByOrderId(order.getId()));
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderByCode(String orderCode, String actorUserId, String actorRole) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));
        enforceOwnership(order.getUserId(), actorUserId, actorRole);
        return OrderDto.from(order, orderItemRepository.findByOrderId(order.getId()));
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderInternal(String orderCode) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));
        return OrderDto.from(order, orderItemRepository.findByOrderId(order.getId()));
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
                    releaseCatalogItemsForOrder(order.getId());
                }
            });
        }

        if (!overdue.isEmpty()) {
            log.info("Expired {} overdue 15-minute stock reservations.", overdue.size());
        }
        return overdue.size();
    }

    @Transactional
    public StockReservationEntity forceReleaseReservation(
            String reservationId,
            String actorUserId,
            String actorRole
    ) {
        StockReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new AppException(OrderErrorCode.RESERVATION_NOT_FOUND));

        enforceOwnership(reservation.getUserId(), actorUserId, actorRole);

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
                releaseCatalogItemsForOrder(order.getId());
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

    @Transactional
    public OrderDto confirmCodOrder(String orderCode) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        if (order.getStatus() == OrderStatus.ROASTING_PACKING && "COD".equalsIgnoreCase(order.getPaymentMethod())) {
            return OrderDto.from(order, orderItemRepository.findByOrderId(order.getId()));
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new AppException(OrderErrorCode.ORDER_INVALID_STATE);
        }

        order.setPaymentMethod("COD");
        order.setStatus(OrderStatus.ROASTING_PACKING);
        OrderEntity saved = orderRepository.save(order);

        reservationRepository.findByOrderCode(orderCode).ifPresent(res -> {
            if (res.getStatus() == ReservationStatus.HOLDING) {
                res.setStatus(ReservationStatus.CONFIRMED);
                reservationRepository.save(res);
            }
        });

        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional
    public OrderDto markOrderRefunded(String orderCode) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        if (order.getStatus() != OrderStatus.REFUNDED) {
            order.setStatus(OrderStatus.REFUNDED);
            order = orderRepository.save(order);

            List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());
            for (OrderItemEntity item : items) {
                if (StringUtils.hasText(item.getFlashSaleItemId())) {
                    productServiceClient.releaseFlashSaleStock(
                            item.getFlashSaleItemId(),
                            order.getUserId(),
                            item.getQuantity()
                    );
                } else {
                    productServiceClient.releaseCatalogStock(
                            item.getSkuId(),
                            item.getSkuCode(),
                            item.getQuantity()
                    );
                }
            }

            reservationRepository.findByOrderCode(orderCode).ifPresent(res -> {
                if (res.getStatus() == ReservationStatus.HOLDING) {
                    res.setStatus(ReservationStatus.RELEASED);
                    reservationRepository.save(res);
                }
            });
        }

        return OrderDto.from(order, orderItemRepository.findByOrderId(order.getId()));
    }

    @Transactional
    public int sweepExpiredReservationsByAdmin(String actorId, String actorEmail) {
        int expiredCount = expireOverdueReservations();
        adminAuditLogService.record(
                actorId,
                actorEmail,
                "RESERVATION_SWEEP_EXPIRED",
                "RESERVATION",
                "BATCH",
                "Quét và thu hồi " + expiredCount + " phiên giữ chỗ quá hạn 15 phút",
                null,
                "expiredCount=" + expiredCount
        );
        return expiredCount;
    }

    @Transactional
    public StockReservationEntity forceReleaseReservationByAdmin(
            String reservationId,
            String actorId,
            String actorEmail
    ) {
        StockReservationEntity released = forceReleaseReservation(reservationId, actorId, "ADMIN");
        adminAuditLogService.record(
                actorId,
                actorEmail,
                "RESERVATION_RELEASED",
                "RESERVATION",
                reservationId,
                "Thu hồi giữ chỗ Flash Sale cho đơn " + released.getOrderCode(),
                "status=HOLDING",
                "status=RELEASED"
        );
        return released;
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
    public PageResponse<OrderDto> listOrdersPage(
            int page,
            int size,
            String keyword,
            OrderStatus status,
            String sortBy
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, buildOrderSort(sortBy));
        Specification<OrderEntity> spec = buildOrderSpecification(keyword, status);

        Page<OrderEntity> result = orderRepository.findAll(spec, pageable);
        List<String> orderIds = result.getContent().stream().map(OrderEntity::getId).toList();
        Map<String, List<OrderItemEntity>> itemsByOrder = orderIds.isEmpty()
                ? Map.of()
                : orderItemRepository.findByOrderIdIn(orderIds).stream()
                        .collect(Collectors.groupingBy(OrderItemEntity::getOrderId));

        List<OrderDto> content = result.getContent().stream()
                .map(o -> OrderDto.from(o, itemsByOrder.getOrDefault(o.getId(), List.of())))
                .toList();

        return PageResponse.of(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportOrdersCsv(String keyword, OrderStatus status, String sortBy) {
        List<OrderEntity> orders = orderRepository.findAll(
                buildOrderSpecification(keyword, status),
                buildOrderSort(sortBy)
        );
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Ma_Don,Khach_Hang,So_Dien_Thoai,Dia_Chi,Phuong_Thuc,Tam_Tinh_VND,Phi_Ship_VND,Giam_Gia_VND,Tong_Tien_VND,Trang_Thai,Ngay_Tao\n");
        for (OrderEntity o : orders) {
            sb.append(csvCell(o.getOrderCode())).append(',')
                    .append(csvCell(o.getRecipientName())).append(',')
                    .append(csvCell(o.getRecipientPhone())).append(',')
                    .append(csvCell(o.getStreetAddress())).append(',')
                    .append(csvCell(o.getPaymentMethod())).append(',')
                    .append(o.getSubtotalAmountVnd()).append(',')
                    .append(o.getShippingFeeVnd()).append(',')
                    .append(o.getDiscountAmountVnd()).append(',')
                    .append(o.getTotalPayableVnd()).append(',')
                    .append(csvCell(o.getStatus() != null ? o.getStatus().name() : "")).append(',')
                    .append(csvCell(o.getCreatedAt() != null ? o.getCreatedAt().toString() : ""))
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private Sort buildOrderSort(String sortBy) {
        return switch (sortBy != null ? sortBy.toUpperCase(Locale.ROOT) : "CREATED_DESC") {
            case "CREATED_ASC" -> Sort.by(Sort.Direction.ASC, "createdAt");
            case "TOTAL_DESC" -> Sort.by(Sort.Direction.DESC, "totalPayableVnd");
            case "TOTAL_ASC" -> Sort.by(Sort.Direction.ASC, "totalPayableVnd");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private Specification<OrderEntity> buildOrderSpecification(String keyword, OrderStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("recipientName")), pattern),
                        cb.like(cb.lower(root.get("recipientPhone")), pattern),
                        cb.like(cb.lower(root.get("streetAddress")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String escaped = raw.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listOrdersByUser(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(o -> OrderDto.from(o, orderItemRepository.findByOrderId(o.getId())))
                .toList();
    }

    @Transactional
    public OrderDto cancelOrderByCustomer(String orderCode, String actorUserId, String actorRole) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));

        enforceOwnership(order.getUserId(), actorUserId, actorRole);

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.PAID) {
            throw new AppException(OrderErrorCode.ORDER_CANNOT_CANCEL);
        }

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
        releaseCatalogItemsForOrder(saved.getId());

        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional
    public OrderDto updateOrderStatus(String orderCode, OrderStatus status) {
        return updateOrderStatus(orderCode, status, null, null);
    }

    @Transactional
    public OrderDto updateOrderStatus(String orderCode, OrderStatus status, String actorId, String actorEmail) {
        OrderEntity order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_NOT_FOUND));
        OrderStatus previous = order.getStatus();
        order.setStatus(status);
        OrderEntity saved = orderRepository.save(order);
        adminAuditLogService.record(
                actorId,
                actorEmail,
                "ORDER_STATUS_UPDATED",
                "ORDER",
                orderCode,
                "Cập nhật trạng thái đơn " + orderCode + " từ " + previous + " sang " + status,
                "status=" + previous,
                "status=" + status
        );
        return OrderDto.from(saved, orderItemRepository.findByOrderId(saved.getId()));
    }

    @Transactional
    public int bulkUpdateStatus(List<String> orderCodes, OrderStatus status) {
        return bulkUpdateStatus(orderCodes, status, null, null);
    }

    @Transactional
    public int bulkUpdateStatus(
            List<String> orderCodes,
            OrderStatus status,
            String actorId,
            String actorEmail
    ) {
        List<OrderEntity> orders = orderRepository.findByOrderCodeIn(orderCodes);
        orders.forEach(o -> o.setStatus(status));
        orderRepository.saveAll(orders);
        if (!orders.isEmpty()) {
            adminAuditLogService.record(
                    actorId,
                    actorEmail,
                    "ORDER_BULK_STATUS_UPDATED",
                    "ORDER",
                    String.join(",", orderCodes),
                    "Cập nhật hàng loạt " + orders.size() + " đơn hàng sang trạng thái " + status,
                    null,
                    "status=" + status + ",count=" + orders.size()
            );
        }
        return orders.size();
    }

    private String normalizePaymentMethod(String method) {
        if (!StringUtils.hasText(method)) {
            return "VNPAY";
        }
        return method.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizePhone(String rawPhone) {
        if (!StringUtils.hasText(rawPhone)) {
            return "";
        }
        String digits = rawPhone.replaceAll("[\\s\\-.()]", "");
        if (digits.startsWith("+84")) {
            return "0" + digits.substring(3);
        }
        if (digits.startsWith("84") && digits.length() == 11) {
            return "0" + digits.substring(2);
        }
        return digits;
    }

    private void enforceOwnership(String ownerUserId, String actorUserId, String actorRole) {
        if ("ADMIN".equals(actorRole)) {
            return;
        }
        if (StringUtils.hasText(actorUserId) && !actorUserId.equals(ownerUserId)) {
            throw new AppException(OrderErrorCode.ORDER_FORBIDDEN);
        }
    }

    private void releaseCatalogItemsForOrder(String orderId) {
        List<OrderItemEntity> items = orderItemRepository.findByOrderId(orderId);
        for (OrderItemEntity item : items) {
            if (!StringUtils.hasText(item.getFlashSaleItemId())) {
                productServiceClient.releaseCatalogStock(item.getSkuId(), item.getSkuCode(), item.getQuantity());
            }
        }
    }

    private record PricingTotals(long subtotal, long shippingFee, long discount, long totalPayable) {}

    private PricingTotals computePricingTotals(
            List<OrderItemEntity> items,
            String voucherCode,
            Long fallbackDiscount
    ) {
        long subtotal = items.stream().mapToLong(OrderItemEntity::getSubtotalVnd).sum();
        long discount = fallbackDiscount != null ? Math.max(0L, fallbackDiscount) : 0L;

        if (productServiceClient.isEnabled()) {
            List<Map<String, Object>> lineInputs = items.stream()
                    .map(i -> Map.<String, Object>of(
                            "skuId", i.getSkuId() != null ? i.getSkuId() : "",
                            "skuCode", i.getSkuCode() != null ? i.getSkuCode() : "",
                            "flashSaleItemId", i.getFlashSaleItemId() != null ? i.getFlashSaleItemId() : "",
                            "weightGrams", i.getWeightGrams(),
                            "quantity", i.getQuantity()
                    ))
                    .toList();
            var quoteOpt = productServiceClient.quotePricing(lineInputs, voucherCode);
            if (quoteOpt.isPresent()) {
                discount = quoteOpt.get().discountAmountVnd();
            }
        }

        long threshold = productServiceClient.getFreeShippingThresholdVnd();
        long shippingFee = subtotal >= threshold ? 0L : STANDARD_SHIPPING_FEE_VND;
        long totalPayable = Math.max(0L, subtotal + shippingFee - discount);
        return new PricingTotals(subtotal, shippingFee, discount, totalPayable);
    }

    private List<OrderItemEntity> buildAuthoritativeItemsAndReserveStock(
            String orderId,
            String userId,
            List<CreateReservationOrderRequest.OrderItemInput> rawItems,
            String fallbackSkuId,
            String fallbackProductName,
            String fallbackSkuCode,
            int fallbackQuantity,
            long fallbackTotalPayable,
            String fallbackFlashSaleItemId,
            String voucherCode,
            boolean reserveFlashSaleStock
    ) {
        List<CreateReservationOrderRequest.OrderItemInput> normalizedInputs;
        if (rawItems != null && !rawItems.isEmpty()) {
            normalizedInputs = rawItems;
        } else {
            int qty = Math.max(1, fallbackQuantity);
            normalizedInputs = List.of(CreateReservationOrderRequest.OrderItemInput.builder()
                    .skuId(fallbackSkuId)
                    .productName(fallbackProductName)
                    .skuCode(fallbackSkuCode)
                    .weightGrams(250)
                    .grindOption("WHOLE_BEAN")
                    .quantity(qty)
                    .unitPriceVnd(fallbackTotalPayable / qty)
                    .subtotalVnd(fallbackTotalPayable)
                    .flashSaleItemId(fallbackFlashSaleItemId)
                    .build());
        }

        if (productServiceClient.isEnabled()) {
            List<Map<String, Object>> lineInputs = normalizedInputs.stream()
                    .map(i -> Map.<String, Object>of(
                            "skuId", i.getSkuId() != null ? i.getSkuId() : "",
                            "skuCode", i.getSkuCode() != null ? i.getSkuCode() : "",
                            "flashSaleItemId", i.getFlashSaleItemId() != null ? i.getFlashSaleItemId() : "",
                            "weightGrams", i.getWeightGrams() != null && i.getWeightGrams() > 0 ? i.getWeightGrams() : 250,
                            "quantity", Math.max(1, i.getQuantity())
                    ))
                    .toList();
            var quote = productServiceClient.quotePricing(lineInputs, voucherCode)
                    .orElseThrow(() -> new AppException(OrderErrorCode.ORDER_PRICING_FAILED));

            List<OrderItemEntity> built = new ArrayList<>();
            for (int idx = 0; idx < quote.items().size(); idx++) {
                ProductServiceClient.QuotedLine q = quote.items().get(idx);
                String grind = idx < normalizedInputs.size() && StringUtils.hasText(normalizedInputs.get(idx).getGrindOption())
                        ? normalizedInputs.get(idx).getGrindOption()
                        : "WHOLE_BEAN";

                if (StringUtils.hasText(q.flashSaleItemId())) {
                    if (reserveFlashSaleStock) {
                        productServiceClient.reserveFlashSaleStock(q.flashSaleItemId(), userId, q.quantity());
                    }
                } else {
                    productServiceClient.reserveCatalogStock(q.skuId(), q.skuCode(), q.quantity());
                }

                built.add(OrderItemEntity.builder()
                        .id("oi-" + UUID.randomUUID().toString().substring(0, 8))
                        .orderId(orderId)
                        .skuId(q.skuId())
                        .productName(q.productName())
                        .skuCode(q.skuCode())
                        .weightGrams(q.weightGrams())
                        .grindOption(grind)
                        .quantity(q.quantity())
                        .unitPriceVnd(q.unitPriceVnd())
                        .subtotalVnd(q.subtotalVnd())
                        .flashSaleItemId(q.flashSaleItemId())
                        .build());
            }
            return built;
        }

        return normalizedInputs.stream()
                .map(item -> {
                    int qty = Math.max(1, item.getQuantity());
                    long unit = Math.max(0L, item.getUnitPriceVnd());
                    return OrderItemEntity.builder()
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
                            .quantity(qty)
                            .unitPriceVnd(unit)
                            .subtotalVnd(unit * qty)
                            .flashSaleItemId(item.getFlashSaleItemId())
                            .build();
                })
                .toList();
    }
}

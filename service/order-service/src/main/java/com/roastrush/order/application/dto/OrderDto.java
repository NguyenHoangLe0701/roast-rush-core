package com.roastrush.order.application.dto;

import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.OrderItemEntity;
import com.roastrush.order.domain.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Matches Frontend Order interface (domain.types.ts) with nested shippingAddress & items[].
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDto {

    private String id;
    private String orderCode;
    private String userId;
    private OrderStatus status;
    private List<OrderItemDto> items;
    private ShippingAddressDto shippingAddress;
    private long subtotalAmountVnd;
    private long shippingFeeVnd;
    private long discountAmountVnd;
    private long totalPayableVnd;
    private String paymentMethod;
    private String createdAt;
    private String paidAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShippingAddressDto {
        private String recipientName;
        private String recipientPhone;
        private String province;
        private String district;
        private String ward;
        private String streetAddress;
        private String deliveryNote;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemDto {
        private String id;
        private String orderId;
        private String skuId;
        private String productName;
        private String skuCode;
        private int weightGrams;
        private String grindOption;
        private int quantity;
        private long unitPriceVnd;
        private long subtotalVnd;
        private String flashSaleItemId;

        public static OrderItemDto from(OrderItemEntity e) {
            return OrderItemDto.builder()
                    .id(e.getId())
                    .orderId(e.getOrderId())
                    .skuId(e.getSkuId())
                    .productName(e.getProductName())
                    .skuCode(e.getSkuCode())
                    .weightGrams(e.getWeightGrams())
                    .grindOption(e.getGrindOption())
                    .quantity(e.getQuantity())
                    .unitPriceVnd(e.getUnitPriceVnd())
                    .subtotalVnd(e.getSubtotalVnd())
                    .flashSaleItemId(e.getFlashSaleItemId())
                    .build();
        }
    }

    public static OrderDto from(OrderEntity entity, List<OrderItemEntity> items) {
        return OrderDto.builder()
                .id(entity.getId())
                .orderCode(entity.getOrderCode())
                .userId(entity.getUserId())
                .status(entity.getStatus())
                .items(items.stream().map(OrderItemDto::from).toList())
                .shippingAddress(ShippingAddressDto.builder()
                        .recipientName(entity.getRecipientName())
                        .recipientPhone(entity.getRecipientPhone())
                        .province(entity.getProvince() != null ? entity.getProvince() : "")
                        .district(entity.getDistrict() != null ? entity.getDistrict() : "")
                        .ward(entity.getWard() != null ? entity.getWard() : "")
                        .streetAddress(entity.getStreetAddress())
                        .deliveryNote(entity.getDeliveryNote())
                        .build())
                .subtotalAmountVnd(entity.getSubtotalAmountVnd() > 0 ? entity.getSubtotalAmountVnd() : entity.getTotalPayableVnd())
                .shippingFeeVnd(entity.getShippingFeeVnd())
                .discountAmountVnd(entity.getDiscountAmountVnd())
                .totalPayableVnd(entity.getTotalPayableVnd())
                .paymentMethod(entity.getPaymentMethod() != null ? entity.getPaymentMethod() : "VNPAY")
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .paidAt(entity.getPaidAt() != null ? entity.getPaidAt().toString() : null)
                .build();
    }
}


package com.roastrush.order.application.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReservationOrderRequest {

    @NotBlank
    private String userId;

    @NotBlank
    private String skuId;

    private String flashSaleItemId;

    private String productName;

    private String skuCode;

    @Min(1)
    private int quantity;

    @NotBlank
    private String recipientName;

    @NotBlank
    private String recipientPhone;

    @NotBlank
    private String streetAddress;

    private String province;
    private String district;
    private String ward;
    private String deliveryNote;

    private Long subtotalAmountVnd;
    private Long shippingFeeVnd;
    private Long discountAmountVnd;

    @Min(0)
    private long totalPayableVnd;

    private Integer ttlMinutes;

    private String voucherCode;

    private String paymentMethod;

    private java.util.List<OrderItemInput> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemInput {
        private String skuId;
        private String productName;
        private String skuCode;
        private Integer weightGrams;
        private String grindOption;
        private int quantity;
        private long unitPriceVnd;
        private long subtotalVnd;
        private String flashSaleItemId;
    }
}


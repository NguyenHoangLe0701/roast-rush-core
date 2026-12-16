package com.roastrush.order.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOrderCheckoutRequest {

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
    private String voucherCode;
    private String paymentMethod;

    private List<CreateReservationOrderRequest.OrderItemInput> items;
}


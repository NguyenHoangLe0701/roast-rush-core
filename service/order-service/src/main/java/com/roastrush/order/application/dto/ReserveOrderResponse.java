package com.roastrush.order.application.dto;

import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.model.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveOrderResponse {

    private String orderCode;
    private String reservationId;
    private String reservationToken;
    private OrderStatus orderStatus;
    private ReservationStatus reservationStatus;
    private String expiresAt;
    private Long totalPayableVnd;
}


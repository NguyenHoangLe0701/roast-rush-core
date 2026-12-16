package com.roastrush.order.application.dto;

import com.roastrush.order.domain.model.OrderStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkUpdateOrderStatusRequest {

    @NotEmpty
    private List<String> orderCodes;

    @NotNull
    private OrderStatus status;
}


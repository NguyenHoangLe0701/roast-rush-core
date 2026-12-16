package com.roastrush.product.application.dto;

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
public class ReserveFlashSaleRequest {

    @NotBlank(message = "Mã suất Flash Sale không được để trống.")
    private String flashSaleItemId;

    @NotBlank(message = "Mã khách hàng không được để trống.")
    private String userId;

    @Min(value = 1, message = "Số lượng đặt tối thiểu là 1.")
    private int quantity;
}


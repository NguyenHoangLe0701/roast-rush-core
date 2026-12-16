package com.roastrush.product.application.dto;

import com.roastrush.product.domain.model.VoucherDiscountType;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateVoucherRequest {

    private String description;
    private VoucherDiscountType discountType;

    @Min(1)
    private Long discountValue;

    @Min(0)
    private Long minOrderVnd;

    private Long maxDiscountVnd;
    private Integer usageLimit;
    private Instant startsAt;
    private Instant expiresAt;
    private Boolean active;
}


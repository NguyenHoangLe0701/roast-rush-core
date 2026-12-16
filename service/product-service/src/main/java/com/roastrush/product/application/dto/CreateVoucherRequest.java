package com.roastrush.product.application.dto;

import com.roastrush.product.domain.model.VoucherDiscountType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateVoucherRequest {

    @NotBlank
    private String code;

    @NotBlank
    private String description;

    @NotNull
    private VoucherDiscountType discountType;

    @Min(1)
    private long discountValue;

    @Min(0)
    private long minOrderVnd;

    private Long maxDiscountVnd;
    private Integer usageLimit;
    private Instant startsAt;
    private Instant expiresAt;
    private Boolean active;
}


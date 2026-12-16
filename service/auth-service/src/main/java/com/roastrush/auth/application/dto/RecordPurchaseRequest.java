package com.roastrush.auth.application.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordPurchaseRequest {

    @Min(value = 1, message = "Giá trị đơn hàng phải lớn hơn 0.")
    private long amountVnd;
}


package com.roastrush.auth.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertUserAddressRequest {

    private String label;

    @NotBlank(message = "Vui lòng nhập họ tên người nhận.")
    private String recipientName;

    @NotBlank(message = "Vui lòng nhập số điện thoại nhận hàng.")
    @Pattern(
            regexp = "^(0|\\+84)[35789][0-9]{8}$",
            message = "Số điện thoại Việt Nam không hợp lệ (VD: 0908123456)."
    )
    private String recipientPhone;

    @NotBlank(message = "Vui lòng chọn Tỉnh / Thành phố.")
    private String province;

    private String district;
    private String ward;

    @NotBlank(message = "Vui lòng nhập số nhà, tên đường.")
    private String streetAddress;

    private boolean defaultAddress;
}


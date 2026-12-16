package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.model.MemberTier;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomerRequest {

    @NotBlank(message = "Họ và tên không được để trống.")
    private String name;

    @NotBlank(message = "Email không được để trống.")
    @Email(message = "Định dạng Email không hợp lệ.")
    private String email;

    @NotBlank(message = "Số điện thoại không được để trống.")
    private String phone;

    private String address;

    private MemberTier tier;
}


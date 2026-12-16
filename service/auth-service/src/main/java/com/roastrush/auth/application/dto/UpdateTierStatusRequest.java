package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTierStatusRequest {

    @NotNull(message = "Hạng thẻ thành viên không được để trống.")
    private MemberTier tier;

    @NotNull(message = "Trạng thái tài khoản không được để trống.")
    private AccountStatus status;
}


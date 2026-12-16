package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerMemberDto {

    private String id;
    private String name;
    private String email;
    private String phone;
    private String address;
    private MemberTier tier;
    private AccountStatus status;
    private int ordersCount;
    private long totalSpent;
    private String joinedAt;

    public static CustomerMemberDto from(UserEntity entity) {
        return CustomerMemberDto.builder()
                .id(entity.getId())
                .name(entity.getFullName())
                .email(entity.getEmail())
                .phone(entity.getPhone())
                .address(entity.getDefaultAddress())
                .tier(entity.getMemberTier())
                .status(entity.getStatus())
                .ordersCount(entity.getOrdersCount())
                .totalSpent(entity.getTotalSpent())
                .joinedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .build();
    }
}


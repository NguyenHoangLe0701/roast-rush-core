package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDto {

    private String id;
    private String fullName;
    private String email;
    private String phone;
    private String defaultAddress;
    private UserRole role;
    private MemberTier memberTier;

    public static UserProfileDto from(UserEntity entity) {
        return UserProfileDto.builder()
                .id(entity.getId())
                .fullName(entity.getFullName())
                .email(entity.getEmail())
                .phone(entity.getPhone())
                .defaultAddress(entity.getDefaultAddress())
                .role(entity.getRole())
                .memberTier(entity.getMemberTier())
                .build();
    }
}


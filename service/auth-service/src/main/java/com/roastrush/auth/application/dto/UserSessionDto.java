package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.entity.RefreshTokenEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSessionDto {

    private String id;
    private String userAgent;
    private String ipAddress;
    private boolean rememberMe;
    private boolean currentSession;
    private String createdAt;
    private String expiresAt;

    public static UserSessionDto from(RefreshTokenEntity entity) {
        return from(entity, null);
    }

    public static UserSessionDto from(RefreshTokenEntity entity, String currentTokenHash) {
        boolean isCurrent = currentTokenHash != null && currentTokenHash.equals(entity.getTokenHash());
        return UserSessionDto.builder()
                .id(entity.getId())
                .userAgent(entity.getUserAgent() != null ? entity.getUserAgent() : "Trình duyệt Web")
                .ipAddress(entity.getIpAddress() != null ? entity.getIpAddress() : "Không xác định")
                .rememberMe(entity.isRememberMe())
                .currentSession(isCurrent)
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .expiresAt(entity.getExpiresAt() != null ? entity.getExpiresAt().toString() : null)
                .build();
    }
}


package com.roastrush.order.application.dto;

import com.roastrush.order.domain.entity.AdminAuditLogEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLogDto {

    private String id;
    private String actorId;
    private String actorEmail;
    private String action;
    private String targetType;
    private String targetId;
    private String summary;
    private String beforeValue;
    private String afterValue;
    private String createdAt;

    public static AdminAuditLogDto from(AdminAuditLogEntity e) {
        return AdminAuditLogDto.builder()
                .id(e.getId())
                .actorId(e.getActorId())
                .actorEmail(e.getActorEmail())
                .action(e.getAction())
                .targetType(e.getTargetType())
                .targetId(e.getTargetId())
                .summary(e.getSummary())
                .beforeValue(e.getBeforeValue())
                .afterValue(e.getAfterValue())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : Instant.now().toString())
                .build();
    }
}


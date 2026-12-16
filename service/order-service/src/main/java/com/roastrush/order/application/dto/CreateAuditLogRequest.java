package com.roastrush.order.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAuditLogRequest {

    private String actorId;
    private String actorEmail;

    @NotBlank
    private String action;

    @NotBlank
    private String targetType;

    @NotBlank
    private String targetId;

    @NotBlank
    private String summary;

    private String beforeValue;
    private String afterValue;
}


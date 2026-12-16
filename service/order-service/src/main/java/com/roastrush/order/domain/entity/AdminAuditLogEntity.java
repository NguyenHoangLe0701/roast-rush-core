package com.roastrush.order.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "admin_audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class AdminAuditLogEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "actor_id", length = 64)
    private String actorId;

    @Column(name = "actor_email", length = 180)
    private String actorEmail;

    @Column(name = "action", length = 80, nullable = false)
    private String action;

    @Column(name = "target_type", length = 40, nullable = false)
    private String targetType;

    @Column(name = "target_id", length = 120, nullable = false)
    private String targetId;

    @Column(name = "summary", length = 500, nullable = false)
    private String summary;

    @Column(name = "before_value", columnDefinition = "TEXT")
    private String beforeValue;

    @Column(name = "after_value", columnDefinition = "TEXT")
    private String afterValue;
}


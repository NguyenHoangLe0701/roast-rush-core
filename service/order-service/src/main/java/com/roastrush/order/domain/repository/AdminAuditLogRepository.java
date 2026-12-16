package com.roastrush.order.domain.repository;

import com.roastrush.order.domain.entity.AdminAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AdminAuditLogRepository
        extends JpaRepository<AdminAuditLogEntity, String>, JpaSpecificationExecutor<AdminAuditLogEntity> {
}


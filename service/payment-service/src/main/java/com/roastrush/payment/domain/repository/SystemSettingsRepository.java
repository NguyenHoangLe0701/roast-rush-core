package com.roastrush.payment.domain.repository;

import com.roastrush.payment.domain.entity.SystemSettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemSettingsRepository extends JpaRepository<SystemSettingsEntity, String> {
}


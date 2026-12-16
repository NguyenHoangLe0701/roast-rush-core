package com.roastrush.auth.domain.repository;

import com.roastrush.auth.domain.entity.PasswordResetOtpEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtpEntity, String> {

    Optional<PasswordResetOtpEntity> findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(String email);
}


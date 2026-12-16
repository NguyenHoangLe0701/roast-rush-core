package com.roastrush.payment.domain.repository;

import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, String> {

    Optional<PaymentTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentTransactionEntity> findTopByOrderCodeOrderByProcessedAtDesc(String orderCode);

    Optional<PaymentTransactionEntity> findTopByOrderCodeOrderByCreatedAtDesc(String orderCode);

    long countByIdempotencyKey(String idempotencyKey);
}


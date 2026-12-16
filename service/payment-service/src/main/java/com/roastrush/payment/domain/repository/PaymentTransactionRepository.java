package com.roastrush.payment.domain.repository;

import com.roastrush.payment.domain.entity.PaymentTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, String>, JpaSpecificationExecutor<PaymentTransactionEntity> {

    Optional<PaymentTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentTransactionEntity> findByTransactionRef(String transactionRef);

    Optional<PaymentTransactionEntity> findTopByOrderCodeOrderByProcessedAtDesc(String orderCode);

    Optional<PaymentTransactionEntity> findTopByOrderCodeOrderByCreatedAtDesc(String orderCode);

    long countByIdempotencyKey(String idempotencyKey);
}


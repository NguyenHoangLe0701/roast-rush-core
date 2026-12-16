package com.roastrush.payment.domain.repository;

import com.roastrush.payment.domain.entity.SettlementOutboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface SettlementOutboxRepository extends JpaRepository<SettlementOutboxEntity, String> {

    List<SettlementOutboxEntity> findByStatusAndNextRetryAtBefore(String status, Instant before);

    List<SettlementOutboxEntity> findByOrderCode(String orderCode);

    List<SettlementOutboxEntity> findAllByOrderByCreatedAtDesc();

    List<SettlementOutboxEntity> findByStatusOrderByCreatedAtDesc(String status);
}


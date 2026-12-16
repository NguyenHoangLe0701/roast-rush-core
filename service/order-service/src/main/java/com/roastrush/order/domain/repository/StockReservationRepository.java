package com.roastrush.order.domain.repository;

import com.roastrush.order.domain.entity.StockReservationEntity;
import com.roastrush.order.domain.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface StockReservationRepository extends JpaRepository<StockReservationEntity, String> {

    List<StockReservationEntity> findByStatus(ReservationStatus status);

    List<StockReservationEntity> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant cutoff);

    Optional<StockReservationEntity> findByOrderCode(String orderCode);
}


package com.roastrush.order.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import com.roastrush.order.domain.model.ReservationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "stock_reservations")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StockReservationEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "reservation_token", length = 80, nullable = false, unique = true)
    private String reservationToken;

    @Column(name = "order_code", length = 40, nullable = false)
    private String orderCode;

    @Column(name = "sku_id", length = 64, nullable = false)
    private String skuId;

    @Column(name = "flash_sale_item_id", length = 64)
    private String flashSaleItemId;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    @Builder.Default
    private ReservationStatus status = ReservationStatus.HOLDING;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}


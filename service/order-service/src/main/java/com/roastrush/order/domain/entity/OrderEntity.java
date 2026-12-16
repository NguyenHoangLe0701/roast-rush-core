package com.roastrush.order.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import com.roastrush.order.domain.model.OrderStatus;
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
@Table(name = "orders")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class OrderEntity extends BaseEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false, updatable = false)
    private String id;

    @Column(name = "order_code", length = 40, nullable = false, unique = true)
    private String orderCode;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "recipient_name", length = 150, nullable = false)
    private String recipientName;

    @Column(name = "recipient_phone", length = 30, nullable = false)
    private String recipientPhone;

    @Column(name = "street_address", length = 300, nullable = false)
    private String streetAddress;

    @Column(name = "province", length = 100)
    private String province;

    @Column(name = "district", length = 100)
    private String district;

    @Column(name = "ward", length = 100)
    private String ward;

    @Column(name = "delivery_note", length = 300)
    private String deliveryNote;

    @Column(name = "subtotal_amount_vnd", nullable = false)
    @Builder.Default
    private long subtotalAmountVnd = 0L;

    @Column(name = "shipping_fee_vnd", nullable = false)
    @Builder.Default
    private long shippingFeeVnd = 0L;

    @Column(name = "discount_amount_vnd", nullable = false)
    @Builder.Default
    private long discountAmountVnd = 0L;

    @Column(name = "total_payable_vnd", nullable = false)
    private long totalPayableVnd;

    @Column(name = "payment_method", length = 20, nullable = false)
    @Builder.Default
    private String paymentMethod = "VNPAY";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    @Column(name = "paid_at")
    private Instant paidAt;
}


package com.roastrush.order.domain.model;

public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    ROASTING_PACKING,
    SHIPPING,
    DELIVERED,
    CANCELLED,
    EXPIRED,
    REFUNDED
}


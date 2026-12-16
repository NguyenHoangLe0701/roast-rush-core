package com.roastrush.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Shared domain integration event published across Kafka between payment, order, and auth services.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderLifecycleEvent {

    public static final String TOPIC_ORDER_EVENTS = "roastrush.order.events";

    private String eventId;
    private String eventType; // ORDER_PAID, ORDER_COD_CONFIRMED, ORDER_REFUNDED
    private String orderCode;
    private String userId;
    private long amountVnd;
    private Instant occurredAt;
}


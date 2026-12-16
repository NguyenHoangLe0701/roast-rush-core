package com.roastrush.order.infrastructure.messaging;

import com.roastrush.common.event.OrderLifecycleEvent;
import com.roastrush.order.application.service.OrderReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
@RequiredArgsConstructor
public class OrderEventKafkaConsumer {

    private final OrderReservationService orderReservationService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 2000, multiplier = 2.0)
    )
    @KafkaListener(
            topics = OrderLifecycleEvent.TOPIC_ORDER_EVENTS,
            groupId = "roastrush-order-group"
    )
    public void onOrderLifecycleEvent(OrderLifecycleEvent event) {
        if (event == null || event.getOrderCode() == null) {
            return;
        }
        switch (event.getEventType()) {
            case "ORDER_PAID" -> orderReservationService.markOrderPaid(event.getOrderCode());
            case "ORDER_COD_CONFIRMED" -> orderReservationService.confirmCodOrder(event.getOrderCode());
            case "ORDER_REFUNDED" -> orderReservationService.markOrderRefunded(event.getOrderCode());
            default -> log.debug("Ignoring unknown order lifecycle event type={}", event.getEventType());
        }
    }

    @DltHandler
    public void handleDlt(OrderLifecycleEvent event) {
        log.error("Order event moved to DLQ after retries: eventId={}, type={}, orderCode={}",
                event != null ? event.getEventId() : "null",
                event != null ? event.getEventType() : "null",
                event != null ? event.getOrderCode() : "null");
    }
}


package com.roastrush.payment.infrastructure.messaging;

import com.roastrush.common.event.OrderLifecycleEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
@RequiredArgsConstructor
public class PaymentKafkaEventPublisher {

    private final KafkaTemplate<String, OrderLifecycleEvent> kafkaTemplate;

    public void publishOrderEvent(String eventType, String orderCode, String userId, long amountVnd) {
        OrderLifecycleEvent event = OrderLifecycleEvent.builder()
                .eventId("evt-" + UUID.randomUUID().toString().substring(0, 8))
                .eventType(eventType)
                .orderCode(orderCode)
                .userId(userId)
                .amountVnd(amountVnd)
                .occurredAt(Instant.now())
                .build();
        kafkaTemplate.send(OrderLifecycleEvent.TOPIC_ORDER_EVENTS, orderCode, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.warn("Kafka publish failed for eventType={}, orderCode={}: {}",
                                eventType, orderCode, ex.getMessage());
                    } else {
                        log.info("Published Kafka event {} for order={} partition={}",
                                eventType, orderCode, result.getRecordMetadata().partition());
                    }
                });
    }
}


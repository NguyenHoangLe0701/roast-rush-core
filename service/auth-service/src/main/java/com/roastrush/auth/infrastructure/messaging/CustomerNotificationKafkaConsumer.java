package com.roastrush.auth.infrastructure.messaging;

import com.roastrush.auth.application.service.EmailNotificationService;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.common.event.OrderLifecycleEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
@RequiredArgsConstructor
public class CustomerNotificationKafkaConsumer {

    private final UserRepository userRepository;
    private final EmailNotificationService emailNotificationService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 2000, multiplier = 2.0)
    )
    @KafkaListener(
            topics = OrderLifecycleEvent.TOPIC_ORDER_EVENTS,
            groupId = "roastrush-auth-group"
    )
    public void onOrderLifecycleEvent(OrderLifecycleEvent event) {
        if (event == null || !StringUtils.hasText(event.getUserId())) {
            return;
        }
        String emailEvent = switch (event.getEventType()) {
            case "ORDER_PAID" -> "PAID";
            case "ORDER_COD_CONFIRMED" -> "COD_CONFIRMED";
            case "ORDER_REFUNDED" -> "REFUNDED";
            default -> null;
        };
        if (emailEvent == null) {
            return;
        }
        userRepository.findById(event.getUserId()).ifPresent(user ->
                emailNotificationService.sendOrderStatusEmail(
                        user.getEmail(),
                        user.getFullName(),
                        event.getOrderCode(),
                        event.getAmountVnd(),
                        emailEvent
                )
        );
    }

    @DltHandler
    public void handleDlt(OrderLifecycleEvent event) {
        log.error("Customer notification event moved to DLQ: eventId={}, type={}, orderCode={}",
                event != null ? event.getEventId() : "null",
                event != null ? event.getEventType() : "null",
                event != null ? event.getOrderCode() : "null");
    }
}


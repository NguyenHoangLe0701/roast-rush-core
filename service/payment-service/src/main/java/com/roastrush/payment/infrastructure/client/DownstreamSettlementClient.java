package com.roastrush.payment.infrastructure.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.security.InternalServiceAuthFilter;
import com.roastrush.payment.domain.model.PaymentErrorCode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.Optional;

/**
 * Fetches authoritative order totals before payment settlement and notifies order-service / auth-service
 * after HMAC-verified payment settles.
 */
@Slf4j
@Component
public class DownstreamSettlementClient {

    private final RestClient orderClient;
    private final RestClient authClient;
    private final boolean enabled;
    private final String internalSecret;

    public DownstreamSettlementClient(
            @Value("${app.services.order-url:http://localhost:8083}") String orderServiceUrl,
            @Value("${app.services.auth-url:http://localhost:8081}") String authServiceUrl,
            @Value("${app.interservice.enabled:false}") boolean enabled,
            @Value("${app.internal.secret:roastrush-local-internal-dev}") String internalSecret
    ) {
        this.enabled = enabled;
        this.internalSecret = internalSecret;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(5000);
        this.orderClient = enabled
                ? RestClient.builder()
                        .requestFactory(requestFactory)
                        .baseUrl(orderServiceUrl)
                        .build()
                : null;
        this.authClient = enabled
                ? RestClient.builder()
                        .requestFactory(requestFactory)
                        .baseUrl(authServiceUrl)
                        .build()
                : null;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public record OrderSummary(String orderCode, String userId, String status, long totalPayableVnd) {}

    @CircuitBreaker(name = "orderService")
    public Optional<OrderSummary> fetchOrderForPayment(String orderCode) {
        if (!enabled || !StringUtils.hasText(orderCode)) {
            return Optional.empty();
        }
        try {
            JsonNode root = orderClient.get()
                    .uri("/api/v1/internal/orders/{orderCode}", orderCode)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null || !root.path("success").asBoolean(false)) {
                throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
            }
            JsonNode data = root.path("data");
            return Optional.of(new OrderSummary(
                    data.path("orderCode").asText(orderCode),
                    data.path("userId").asText(""),
                    data.path("status").asText(""),
                    data.path("totalPayableVnd").asLong(0L)
            ));
        } catch (RestClientResponseException ex) {
            throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE,
                    "Không tìm thấy đơn hàng hoặc không thể xác thực trạng thái đơn hàng.");
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Could not fetch order {} from order-service: {}", orderCode, ex.getMessage());
            throw new AppException(PaymentErrorCode.PAYMENT_ORDER_NOT_PAYABLE,
                    "Không thể kết nối order-service để xác thực đơn hàng.");
        }
    }

    @CircuitBreaker(name = "orderService")
    public boolean notifyOrderPaid(String orderCode) {
        if (!enabled || !StringUtils.hasText(orderCode)) {
            return true;
        }
        try {
            orderClient.post()
                    .uri("/api/v1/internal/orders/{orderCode}/mark-paid", orderCode)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to notify order-service mark-paid for {}: {}", orderCode, ex.getMessage());
            return false;
        }
    }

    public boolean notifyOrderCodConfirmed(String orderCode) {
        if (!enabled || !StringUtils.hasText(orderCode)) {
            return true;
        }
        try {
            orderClient.post()
                    .uri("/api/v1/internal/orders/{orderCode}/confirm-cod", orderCode)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to notify order-service confirm-cod for {}: {}", orderCode, ex.getMessage());
            return false;
        }
    }

    @CircuitBreaker(name = "authService")
    public boolean notifyCustomerPurchase(String userId, long amountVnd) {
        if (!enabled || !StringUtils.hasText(userId) || amountVnd <= 0) {
            return true;
        }
        try {
            authClient.post()
                    .uri("/api/v1/internal/customers/{userId}/purchases", userId)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amountVnd", amountVnd))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to notify auth-service purchase for user {}: {}", userId, ex.getMessage());
            return false;
        }
    }

    public boolean notifyOrderRefunded(String orderCode) {
        if (!enabled || !StringUtils.hasText(orderCode)) {
            return true;
        }
        try {
            orderClient.post()
                    .uri("/api/v1/internal/orders/{orderCode}/mark-refunded", orderCode)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to notify order-service mark-refunded for {}: {}", orderCode, ex.getMessage());
            return false;
        }
    }

    public void recordAuditLog(
            String actorId,
            String actorEmail,
            String action,
            String targetType,
            String targetId,
            String summary,
            String beforeValue,
            String afterValue
    ) {
        if (!enabled) {
            return;
        }
        try {
            orderClient.post()
                    .uri("/api/v1/internal/audit-logs")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "actorId", StringUtils.hasText(actorId) ? actorId : "admin",
                            "actorEmail", StringUtils.hasText(actorEmail) ? actorEmail : "admin@roastrush.vn",
                            "action", action,
                            "targetType", targetType,
                            "targetId", targetId,
                            "summary", summary,
                            "beforeValue", beforeValue != null ? beforeValue : "",
                            "afterValue", afterValue != null ? afterValue : ""
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Failed to send audit log {} for target {}: {}", action, targetId, ex.getMessage());
        }
    }

    public void notifyOrderEmail(String userId, String orderCode, long amountVnd, String eventType) {
        if (!enabled || !StringUtils.hasText(userId) || !StringUtils.hasText(orderCode)) {
            return;
        }
        try {
            authClient.post()
                    .uri("/api/v1/internal/notifications/order-email")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "userId", userId,
                            "orderCode", orderCode,
                            "amountVnd", amountVnd,
                            "eventType", eventType
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Failed to send {} email notification for order {}: {}", eventType, orderCode, ex.getMessage());
        }
    }
}

package com.roastrush.payment.infrastructure.client;

import com.roastrush.common.security.InternalServiceAuthFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Notifies order-service (mark PAID + confirm reservation) and auth-service (accumulate spend + tier upgrade)
 * after an HMAC-verified payment settles.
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
        this.orderClient = enabled
                ? RestClient.builder()
                        .requestFactory(new SimpleClientHttpRequestFactory())
                        .baseUrl(orderServiceUrl)
                        .build()
                : null;
        this.authClient = enabled
                ? RestClient.builder()
                        .requestFactory(new SimpleClientHttpRequestFactory())
                        .baseUrl(authServiceUrl)
                        .build()
                : null;
    }

    public void notifyOrderPaid(String orderCode) {
        if (!enabled || !StringUtils.hasText(orderCode)) {
            return;
        }
        try {
            orderClient.post()
                    .uri("/api/v1/internal/orders/{orderCode}/mark-paid", orderCode)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Failed to notify order-service mark-paid for {}: {}", orderCode, ex.getMessage());
        }
    }

    public void notifyCustomerPurchase(String userId, long amountVnd) {
        if (!enabled || !StringUtils.hasText(userId) || amountVnd <= 0) {
            return;
        }
        try {
            authClient.post()
                    .uri("/api/v1/internal/customers/{userId}/purchases", userId)
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amountVnd", amountVnd))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Failed to notify auth-service purchase for user {}: {}", userId, ex.getMessage());
        }
    }
}

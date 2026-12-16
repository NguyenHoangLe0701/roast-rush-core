package com.roastrush.product.infrastructure.client;

import com.roastrush.common.security.InternalServiceAuthFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Slf4j
@Component
public class AdminAuditClient {

    private final RestClient orderClient;
    private final boolean enabled;
    private final String internalSecret;

    public AdminAuditClient(
            @Value("${app.services.order-url:http://localhost:8083}") String orderServiceUrl,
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
    }

    public void record(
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
            log.warn("Failed to send audit log {} from product-service: {}", action, ex.getMessage());
        }
    }
}


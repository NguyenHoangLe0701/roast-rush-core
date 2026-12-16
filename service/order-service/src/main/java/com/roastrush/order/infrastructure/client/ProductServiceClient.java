package com.roastrush.order.infrastructure.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Inter-service HTTP client calling product-service to reserve/release Flash Sale stock.
 */
@Slf4j
@Component
public class ProductServiceClient {

    private final RestClient restClient;
    private final boolean enabled;

    public ProductServiceClient(
            @Value("${app.services.product-url:http://localhost:8082}") String productServiceUrl,
            @Value("${app.interservice.enabled:false}") boolean enabled
    ) {
        this.enabled = enabled;
        this.restClient = enabled
                ? RestClient.builder()
                        .requestFactory(new SimpleClientHttpRequestFactory())
                        .baseUrl(productServiceUrl)
                        .build()
                : null;
    }

    public void reserveFlashSaleStock(String flashSaleItemId, String userId, int quantity) {
        if (!enabled || !StringUtils.hasText(flashSaleItemId)) {
            return;
        }
        try {
            restClient.post()
                    .uri("/api/v1/flash-sales/reserve")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "flashSaleItemId", flashSaleItemId,
                            "userId", userId,
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not reserve stock in product-service for item {}: {}", flashSaleItemId, ex.getMessage());
        }
    }

    public void releaseFlashSaleStock(String flashSaleItemId, String userId, int quantity) {
        if (!enabled || !StringUtils.hasText(flashSaleItemId)) {
            return;
        }
        try {
            restClient.post()
                    .uri("/api/v1/flash-sales/release")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "flashSaleItemId", flashSaleItemId,
                            "userId", userId,
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not release stock in product-service for item {}: {}", flashSaleItemId, ex.getMessage());
        }
    }
}

package com.roastrush.order.infrastructure.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.security.InternalServiceAuthFilter;
import com.roastrush.order.domain.model.OrderErrorCode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Inter-service HTTP client calling product-service (pricing, Flash Sale, catalog stock)
 * and payment-service (public shipping threshold).
 */
@Slf4j
@Component
public class ProductServiceClient {

    private static final long DEFAULT_FREE_SHIPPING_THRESHOLD_VND = 500_000L;

    private final RestClient productClient;
    private final RestClient paymentClient;
    private final boolean enabled;
    private final String internalSecret;

    public ProductServiceClient(
            @Value("${app.services.product-url:http://localhost:8082}") String productServiceUrl,
            @Value("${app.services.payment-url:http://localhost:8084}") String paymentServiceUrl,
            @Value("${app.interservice.enabled:false}") boolean enabled,
            @Value("${app.internal.secret:roastrush-local-internal-dev}") String internalSecret
    ) {
        this.enabled = enabled;
        this.internalSecret = internalSecret;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(5000);
        this.productClient = enabled
                ? RestClient.builder()
                        .requestFactory(requestFactory)
                        .baseUrl(productServiceUrl)
                        .build()
                : null;
        this.paymentClient = enabled
                ? RestClient.builder()
                        .requestFactory(requestFactory)
                        .baseUrl(paymentServiceUrl)
                        .build()
                : null;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public record QuotedLine(
            String skuId,
            String productId,
            String productName,
            String skuCode,
            int weightGrams,
            int quantity,
            long unitPriceVnd,
            long subtotalVnd,
            String flashSaleItemId
    ) {}

    public record PricingQuoteResult(
            List<QuotedLine> items,
            long subtotalAmountVnd,
            long discountAmountVnd,
            String appliedVoucherCode
    ) {}

    @CircuitBreaker(name = "productService")
    public Optional<PricingQuoteResult> quotePricing(
            List<Map<String, Object>> lineInputs,
            String voucherCode
    ) {
        if (!enabled || lineInputs == null || lineInputs.isEmpty()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = voucherCode != null && !voucherCode.isBlank()
                    ? Map.of("items", lineInputs, "voucherCode", voucherCode)
                    : Map.of("items", lineInputs);
            JsonNode root = productClient.post()
                    .uri("/api/v1/internal/pricing/quote")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null || !root.path("success").asBoolean(false)) {
                throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED);
            }
            JsonNode data = root.path("data");
            List<QuotedLine> quoted = new java.util.ArrayList<>();
            for (JsonNode n : data.path("items")) {
                quoted.add(new QuotedLine(
                        n.path("skuId").asText(),
                        n.path("productId").asText(),
                        n.path("productName").asText(),
                        n.path("skuCode").asText(),
                        n.path("weightGrams").asInt(250),
                        n.path("quantity").asInt(1),
                        n.path("unitPriceVnd").asLong(0L),
                        n.path("subtotalVnd").asLong(0L),
                        n.path("flashSaleItemId").isNull() || n.path("flashSaleItemId").asText().isBlank()
                                ? null
                                : n.path("flashSaleItemId").asText()
                ));
            }
            return Optional.of(new PricingQuoteResult(
                    quoted,
                    data.path("subtotalAmountVnd").asLong(0L),
                    data.path("discountAmountVnd").asLong(0L),
                    data.path("appliedVoucherCode").asText(null)
            ));
        } catch (RestClientResponseException ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, extractRemoteMessage(ex));
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, "Không thể xác thực giá sản phẩm từ product-service.");
        }
    }

    public long getFreeShippingThresholdVnd() {
        if (!enabled) {
            return DEFAULT_FREE_SHIPPING_THRESHOLD_VND;
        }
        try {
            JsonNode root = paymentClient.get()
                    .uri("/api/v1/settings/public")
                    .retrieve()
                    .body(JsonNode.class);
            if (root != null && root.path("success").asBoolean(false)) {
                return root.path("data").path("freeShippingThresholdVnd").asLong(DEFAULT_FREE_SHIPPING_THRESHOLD_VND);
            }
        } catch (Exception ex) {
            log.warn("Could not fetch public settings from payment-service: {}", ex.getMessage());
        }
        return DEFAULT_FREE_SHIPPING_THRESHOLD_VND;
    }

    public void reserveFlashSaleStock(String flashSaleItemId, String userId, int quantity) {
        if (!enabled || !StringUtils.hasText(flashSaleItemId)) {
            return;
        }
        try {
            productClient.post()
                    .uri("/api/v1/internal/flash-sales/reserve")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "flashSaleItemId", flashSaleItemId,
                            "userId", userId,
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, extractRemoteMessage(ex));
        } catch (Exception ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, "Không thể giữ suất Flash Sale lúc này.");
        }
    }

    public void releaseFlashSaleStock(String flashSaleItemId, String userId, int quantity) {
        if (!enabled || !StringUtils.hasText(flashSaleItemId)) {
            return;
        }
        try {
            productClient.post()
                    .uri("/api/v1/internal/flash-sales/release")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "flashSaleItemId", flashSaleItemId,
                            "userId", userId,
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not release flash sale stock in product-service for item {}: {}", flashSaleItemId, ex.getMessage());
        }
    }

    @CircuitBreaker(name = "productService")
    public void reserveCatalogStock(String skuId, String skuCode, int quantity) {
        if (!enabled || quantity <= 0) {
            return;
        }
        try {
            productClient.post()
                    .uri("/api/v1/internal/catalog/reserve")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "skuId", skuId != null ? skuId : "",
                            "skuCode", skuCode != null ? skuCode : "",
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, extractRemoteMessage(ex));
        } catch (Exception ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, "Không thể giữ tồn kho sản phẩm lúc này.");
        }
    }

    public void releaseCatalogStock(String skuId, String skuCode, int quantity) {
        if (!enabled || quantity <= 0) {
            return;
        }
        try {
            productClient.post()
                    .uri("/api/v1/internal/catalog/release")
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "skuId", skuId != null ? skuId : "",
                            "skuCode", skuCode != null ? skuCode : "",
                            "quantity", quantity
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not release catalog stock in product-service for sku {}: {}", skuId, ex.getMessage());
        }
    }

    public void consumeVoucher(String voucherCode) {
        if (!enabled || !StringUtils.hasText(voucherCode)) {
            return;
        }
        try {
            productClient.post()
                    .uri("/api/v1/internal/vouchers/{code}/consume", voucherCode.trim().toUpperCase())
                    .header(InternalServiceAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new AppException(OrderErrorCode.ORDER_PRICING_FAILED, extractRemoteMessage(ex));
        } catch (Exception ex) {
            log.warn("Could not consume voucher {} in product-service: {}", voucherCode, ex.getMessage());
        }
    }

    private String extractRemoteMessage(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (StringUtils.hasText(body) && body.contains("\"message\"")) {
            int idx = body.indexOf("\"message\":\"");
            if (idx >= 0) {
                int start = idx + 11;
                int end = body.indexOf("\"", start);
                if (end > start) {
                    return body.substring(start, end);
                }
            }
        }
        return "Không thể giữ kho hoặc xác thực giá từ product-service (" + ex.getStatusCode().value() + ").";
    }
}
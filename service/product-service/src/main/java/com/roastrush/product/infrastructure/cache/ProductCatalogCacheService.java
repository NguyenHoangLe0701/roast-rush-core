package com.roastrush.product.infrastructure.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.product.application.dto.ProductDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Lightweight Redis cache for public catalog listings with graceful DB fallback when Redis is disabled.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCatalogCacheService {

    private static final String CATALOG_KEY = "roastrush:catalog:active-products";
    private static final Duration CATALOG_TTL = Duration.ofSeconds(60);

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectMapper objectMapper;

    @Value("${app.cache.redis-enabled:false}")
    private boolean redisCacheEnabled;

    public Optional<List<ProductDto>> getCachedActiveProducts() {
        if (!redisCacheEnabled) {
            return Optional.empty();
        }
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis == null) {
            return Optional.empty();
        }
        try {
            String json = redis.opsForValue().get(CATALOG_KEY);
            if (!StringUtils.hasText(json)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, new TypeReference<>() {}));
        } catch (Exception ex) {
            log.debug("Catalog Redis cache read bypassed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public void cacheActiveProducts(List<ProductDto> products) {
        if (!redisCacheEnabled || products == null) {
            return;
        }
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis == null) {
            return;
        }
        try {
            redis.opsForValue().set(CATALOG_KEY, objectMapper.writeValueAsString(products), CATALOG_TTL);
        } catch (Exception ex) {
            log.debug("Catalog Redis cache write skipped: {}", ex.getMessage());
        }
    }

    public void evictCatalogCache() {
        if (!redisCacheEnabled) {
            return;
        }
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis == null) {
            return;
        }
        try {
            redis.delete(CATALOG_KEY);
        } catch (Exception ex) {
            log.debug("Catalog Redis cache eviction skipped: {}", ex.getMessage());
        }
    }
}


package com.roastrush.product.infrastructure.engine;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Atomic Flash Sale stock & anti-scalping quota engine backed by Redis Lua Scripts
 * with deterministic thread-safe in-JVM execution when Redis is disabled.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FlashSaleLuaEngine {

    private final StringRedisTemplate redisTemplate;

    @Value("${app.flashsale.redis-enabled:false}")
    private boolean redisEnabled;

    private DefaultRedisScript<Long> reserveScript;
    private DefaultRedisScript<Long> releaseScript;

    private final ConcurrentHashMap<String, StockBucket> localBuckets = new ConcurrentHashMap<>();

    @PostConstruct
    void initScripts() {
        reserveScript = new DefaultRedisScript<>();
        reserveScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("scripts/reserve_flashsale_stock.lua")));
        reserveScript.setResultType(Long.class);

        releaseScript = new DefaultRedisScript<>();
        releaseScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("scripts/release_flashsale_stock.lua")));
        releaseScript.setResultType(Long.class);
    }

    public void warmupStock(String flashSaleItemId, int stock, int maxPerCustomer) {
        if (redisEnabled) {
            try {
                redisTemplate.opsForValue().set(stockKey(flashSaleItemId), String.valueOf(stock));
            } catch (Exception ex) {
                log.warn("Redis unavailable during warmup, falling back to local atomic bucket: {}", ex.getMessage());
            }
        }
        StockBucket bucket = localBuckets.computeIfAbsent(flashSaleItemId, k -> new StockBucket());
        bucket.lock.lock();
        try {
            bucket.remainingStock = stock;
            bucket.maxPerCustomer = maxPerCustomer;
            bucket.userQuotas.clear();
        } finally {
            bucket.lock.unlock();
        }
    }

    /**
     * @return 1 if reserved, -1 if sold out / insufficient stock, -2 if per-customer quota exceeded
     */
    public long reserveStockAtomically(String flashSaleItemId, String userId, int quantity, int maxPerCustomer) {
        if (redisEnabled) {
            try {
                Long result = redisTemplate.execute(
                        reserveScript,
                        List.of(stockKey(flashSaleItemId), quotaKey(flashSaleItemId, userId)),
                        String.valueOf(quantity),
                        String.valueOf(maxPerCustomer)
                );
                if (result != null) {
                    return result;
                }
            } catch (Exception ex) {
                log.warn("Redis Lua reserve failed, using local atomic engine: {}", ex.getMessage());
            }
        }

        StockBucket bucket = localBuckets.computeIfAbsent(flashSaleItemId, k -> new StockBucket());
        bucket.lock.lock();
        try {
            if (bucket.remainingStock < quantity) {
                return -1L;
            }
            int currentUserQty = bucket.userQuotas.getOrDefault(userId, 0);
            int effectiveLimit = bucket.maxPerCustomer > 0 ? bucket.maxPerCustomer : maxPerCustomer;
            if (currentUserQty + quantity > effectiveLimit) {
                return -2L;
            }
            bucket.remainingStock -= quantity;
            bucket.userQuotas.put(userId, currentUserQty + quantity);
            return 1L;
        } finally {
            bucket.lock.unlock();
        }
    }

    public int releaseStockAtomically(String flashSaleItemId, String userId, int quantity) {
        if (redisEnabled) {
            try {
                redisTemplate.execute(
                        releaseScript,
                        List.of(stockKey(flashSaleItemId), quotaKey(flashSaleItemId, userId)),
                        String.valueOf(quantity)
                );
            } catch (Exception ex) {
                log.warn("Redis Lua release failed, using local atomic engine: {}", ex.getMessage());
            }
        }

        StockBucket bucket = localBuckets.computeIfAbsent(flashSaleItemId, k -> new StockBucket());
        bucket.lock.lock();
        try {
            bucket.remainingStock += quantity;
            int currentUserQty = bucket.userQuotas.getOrDefault(userId, 0);
            int nextQuota = Math.max(0, currentUserQty - quantity);
            if (nextQuota == 0) {
                bucket.userQuotas.remove(userId);
            } else {
                bucket.userQuotas.put(userId, nextQuota);
            }
            return bucket.remainingStock;
        } finally {
            bucket.lock.unlock();
        }
    }

    public int getRemainingStock(String flashSaleItemId) {
        if (redisEnabled) {
            try {
                String raw = redisTemplate.opsForValue().get(stockKey(flashSaleItemId));
                if (raw != null) {
                    return Math.max(0, Integer.parseInt(raw));
                }
            } catch (Exception ex) {
                log.warn("Redis read failed in getRemainingStock, falling back to local bucket: {}", ex.getMessage());
            }
        }
        StockBucket bucket = localBuckets.get(flashSaleItemId);
        if (bucket == null) {
            return 0;
        }
        bucket.lock.lock();
        try {
            return bucket.remainingStock;
        } finally {
            bucket.lock.unlock();
        }
    }

    private String stockKey(String flashSaleItemId) {
        return "flashsale:stock:" + flashSaleItemId;
    }

    private String quotaKey(String flashSaleItemId, String userId) {
        return "flashsale:quota:" + flashSaleItemId + ":" + userId;
    }

    private static final class StockBucket {
        private final ReentrantLock lock = new ReentrantLock();
        private int remainingStock = 0;
        private int maxPerCustomer = 2;
        private final Map<String, Integer> userQuotas = new ConcurrentHashMap<>();
    }
}


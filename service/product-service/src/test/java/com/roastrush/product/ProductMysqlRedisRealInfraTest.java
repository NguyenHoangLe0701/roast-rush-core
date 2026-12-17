package com.roastrush.product;

import com.roastrush.product.domain.entity.ProductSkuEntity;
import com.roastrush.product.domain.repository.ProductSkuRepository;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-infrastructure integration smoke test targeting MySQL 8 (Flyway + @Version locking)
 * and Redis 7 (atomic Lua Flash Sale deduction).
 * Excluded from fast offline H2 test runs via Surefire excludedGroups=real-infra;
 * executed via infra/scripts/run-real-infra-tests.sh.
 */
@Tag("real-infra")
@SpringBootTest
@ActiveProfiles("mysql")
class ProductMysqlRedisRealInfraTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductSkuRepository productSkuRepository;

    @Autowired
    private FlashSaleLuaEngine flashSaleLuaEngine;

    @Test
    @DisplayName("Flyway migrations applied cleanly on real MySQL 8")
    void flywayMigrationsAppliedOnMysql() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history_product WHERE success = 1",
                Integer.class
        );
        assertThat(count).isNotNull().isGreaterThan(0);
    }

    @Test
    @DisplayName("Optimistic @Version and atomic SKU decrement prevent negative inventory on MySQL 8")
    void atomicSkuStockDecrementPreventsOversell() {
        String skuId = "real-infra-sku-" + UUID.randomUUID().toString().substring(0, 8);
        ProductSkuEntity saved = productSkuRepository.save(ProductSkuEntity.builder()
                .id(skuId)
                .productId("prod-real-infra")
                .skuCode("REAL-" + skuId)
                .weightGrams(250)
                .grindOption("WHOLE_BEAN")
                .basePriceVnd(450000L)
                .availableStock(2)
                .reservedStock(0)
                .active(true)
                .build());

        assertThat(saved.getVersion()).isNotNull();
        int first = productSkuRepository.decrementStockAtomically(skuId, 2);
        int second = productSkuRepository.decrementStockAtomically(skuId, 1);

        assertThat(first).isEqualTo(1);
        assertThat(second).isEqualTo(0);

        productSkuRepository.deleteById(skuId);
    }

    @Test
    @DisplayName("Redis 7 Lua script enforces atomic Flash Sale stock limit")
    void redisLuaFlashSaleDeduction() {
        String itemId = "real-infra-fs-" + UUID.randomUUID().toString().substring(0, 8);
        flashSaleLuaEngine.warmupStock(itemId, 1, 1);

        long firstStatus = flashSaleLuaEngine.reserveStockAtomically(itemId, "user-real-1", 1, 1);
        long secondStatus = flashSaleLuaEngine.reserveStockAtomically(itemId, "user-real-2", 1, 1);

        assertThat(firstStatus).isEqualTo(1L);
        assertThat(secondStatus).isEqualTo(-1L);
    }

    @Test
    @DisplayName("[FLASH-028] Releasing reservation in Redis 7 restores user quota so user can reserve again")
    void redisLuaReleaseRestoresUserQuota() {
        String itemId = "real-infra-quota-" + UUID.randomUUID().toString().substring(0, 8);
        flashSaleLuaEngine.warmupStock(itemId, 10, 2);

        long first = flashSaleLuaEngine.reserveStockAtomically(itemId, "user-quota-1", 2, 2);
        long overQuota = flashSaleLuaEngine.reserveStockAtomically(itemId, "user-quota-1", 1, 2);
        int remainingAfterRelease = flashSaleLuaEngine.releaseStockAtomically(itemId, "user-quota-1", 2);
        long reReserve = flashSaleLuaEngine.reserveStockAtomically(itemId, "user-quota-1", 2, 2);

        assertThat(first).isEqualTo(8L);
        assertThat(overQuota).isEqualTo(-2L);
        assertThat(remainingAfterRelease).isEqualTo(10);
        assertThat(reReserve).isEqualTo(8L);
    }
}


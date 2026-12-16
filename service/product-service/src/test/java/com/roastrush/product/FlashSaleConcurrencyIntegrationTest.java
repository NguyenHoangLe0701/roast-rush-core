package com.roastrush.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.product.application.dto.ReserveFlashSaleRequest;
import com.roastrush.product.application.dto.ValidateVoucherRequest;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.repository.FlashSaleItemRepository;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlashSaleConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FlashSaleItemRepository flashSaleItemRepository;

    @Autowired
    private FlashSaleLuaEngine luaEngine;

    @Test
    @DisplayName("1. 100 concurrent threads competing for 10 Panama Geisha bags: exactly 10 succeed, 0 overselling")
    void hundredConcurrentThreadsForTenBags_zeroOverselling() throws Exception {
        String itemId = "fs-concurrency-100";
        flashSaleItemRepository.save(FlashSaleItemEntity.builder()
                .id(itemId)
                .campaignId("fs-camp-concurrency")
                .productId("prod-01")
                .productName("Panama Geisha Concurrency Lot")
                .skuCode("PNM-CONC-10")
                .originalPriceVnd(1250000L)
                .salePriceVnd(890000L)
                .totalAllocatedStock(10)
                .remainingStock(10)
                .soldQuantity(0)
                .maxPerCustomer(2)
                .build());
        luaEngine.warmupStock(itemId, 10, 2);

        int totalThreads = 100;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startGun = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger soldOutCount = new AtomicInteger(0);

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < totalThreads; i++) {
            final int userIdx = i;
            tasks.add(() -> {
                readyLatch.countDown();
                startGun.await();

                ReserveFlashSaleRequest req = ReserveFlashSaleRequest.builder()
                        .flashSaleItemId(itemId)
                        .userId("concurrent-usr-" + userIdx)
                        .quantity(1)
                        .build();

                MvcResult res = mockMvc.perform(post("/api/v1/flash-sales/reserve")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                        .andReturn();

                int status = res.getResponse().getStatus();
                if (status == 200) {
                    successCount.incrementAndGet();
                } else if (status == 409) {
                    soldOutCount.incrementAndGet();
                }
                return null;
            });
        }

        List<Future<Void>> futures = new ArrayList<>();
        for (Callable<Void> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await();
        startGun.countDown();

        for (Future<Void> f : futures) {
            f.get();
        }
        executor.shutdown();

        FlashSaleItemEntity persisted = flashSaleItemRepository.findById(itemId).orElseThrow();
        assertThat(successCount.get()).isEqualTo(10);
        assertThat(soldOutCount.get()).isEqualTo(90);
        assertThat(luaEngine.getRemainingStock(itemId)).isZero();
        assertThat(persisted.getRemainingStock()).isZero();
        assertThat(persisted.getSoldQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("2. Anti-scalping per-customer quota blocks exceeding maxPerCustomer with 409 FLASH_SALE_QUOTA_EXCEEDED")
    void exceedCustomerQuota_returnsConflictQuotaExceeded() throws Exception {
        String itemId = "fs-quota-test";
        flashSaleItemRepository.save(FlashSaleItemEntity.builder()
                .id(itemId)
                .campaignId("fs-camp-quota")
                .productId("prod-01")
                .productName("Panama Geisha Quota Test")
                .skuCode("PNM-QUOTA-2")
                .originalPriceVnd(1250000L)
                .salePriceVnd(890000L)
                .totalAllocatedStock(20)
                .remainingStock(20)
                .soldQuantity(0)
                .maxPerCustomer(2)
                .build());
        luaEngine.warmupStock(itemId, 20, 2);

        ReserveFlashSaleRequest firstTwo = ReserveFlashSaleRequest.builder()
                .flashSaleItemId(itemId)
                .userId("greedy-buyer")
                .quantity(2)
                .build();

        mockMvc.perform(post("/api/v1/flash-sales/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstTwo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.remainingStock").value(18));

        ReserveFlashSaleRequest thirdBag = ReserveFlashSaleRequest.builder()
                .flashSaleItemId(itemId)
                .userId("greedy-buyer")
                .quantity(1)
                .build();

        mockMvc.perform(post("/api/v1/flash-sales/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(thirdBag)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("FLASH_SALE_QUOTA_EXCEEDED"));
    }

    @Test
    @DisplayName("3. Warm-up Redis endpoint & voucher ROAST50K validation succeed")
    void warmupAndValidateVoucher_succeed() throws Exception {
        mockMvc.perform(post("/api/v1/admin/flash-sales/camp-geisha-2026/warmup-redis")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warmedItems").value(3));

        ValidateVoucherRequest voucherReq = ValidateVoucherRequest.builder()
                .code("ROAST50K")
                .orderSubtotalVnd(890000L)
                .build();

        mockMvc.perform(post("/api/v1/vouchers/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(voucherReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.discountAmountVnd").value(50000));
    }

    @Test
    @DisplayName("4. Admin can update product (PUT) and create/delete vouchers cleanly; CUSTOMER receives 403")
    void adminUpdateProductAndVoucherLifecycle_succeed() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/products/prod-01")
                        .header("X-User-Role", "CUSTOMER")
                        .header("X-User-Email", "minhquan@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableStock\": 40, \"basePriceVnd\": 1290000}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/admin/products/prod-01")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableStock\": 40, \"basePriceVnd\": 1290000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skus[0].availableStock").value(40))
                .andExpect(jsonPath("$.data.skus[0].basePriceVnd").value(1290000));

        mockMvc.perform(post("/api/v1/admin/vouchers")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TESTVIP\",\"description\":\"Test\",\"discountType\":\"FIXED\",\"discountValue\":40000,\"minOrderVnd\":200000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("TESTVIP"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/admin/vouchers/TESTVIP")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("5. Active campaign endpoint returns storefront-shaped campaign with seeded items")
    void activeCampaign_returnsStorefrontShape() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/flash-sales/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("camp-geisha-2026"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.serverCurrentTime").isNotEmpty())
                .andExpect(jsonPath("$.data.items[?(@.id=='fs-item-01')].skuId").value("sku-prod-01"))
                .andExpect(jsonPath("$.data.items[?(@.id=='fs-item-03')].salePriceVnd").value(269000));
    }

    @Test
    @DisplayName("6. Creating a product persists description, thumbnail and tasting notes")
    void createProduct_persistsDescriptiveFields() throws Exception {
        String body = "{\"name\":\"Kenya AA Test Lot\",\"originCountry\":\"Kenya\",\"region\":\"Nyeri\","
                + "\"skuCode\":\"KEN-AA-TEST\",\"basePriceVnd\":720000,\"availableStock\":12,"
                + "\"shortDescription\":\"Blackcurrant & citrus\",\"tastingNotes\":[\"Blackcurrant\",\"Citrus\"]}";
        mockMvc.perform(post("/api/v1/admin/products")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shortDescription").value("Blackcurrant & citrus"))
                .andExpect(jsonPath("$.data.coffeeMetadata.tastingNotes[0]").value("Blackcurrant"))
                .andExpect(jsonPath("$.data.skus[0].skuCode").value("KEN-AA-TEST"));
    }

    @Test
    @DisplayName("7. Internal pricing quote & catalog reserve/release enforce X-Internal-Secret and prevent oversell")
    void internalQuoteAndCatalogStock_enforced() throws Exception {
        String quoteBody = "{\"items\":[{\"skuId\":\"sku-prod-02\",\"quantity\":1,\"weightGrams\":250}],\"voucherCode\":\"ROAST50K\"}";
        mockMvc.perform(post("/api/v1/internal/pricing/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/internal/pricing/quote")
                        .header("X-Internal-Secret", "roastrush-local-internal-dev")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.subtotalAmountVnd").value(680000))
                .andExpect(jsonPath("$.data.discountAmountVnd").value(50000));

        mockMvc.perform(post("/api/v1/internal/catalog/reserve")
                        .header("X-Internal-Secret", "roastrush-local-internal-dev")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"sku-prod-02\",\"quantity\":2}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/internal/catalog/reserve")
                        .header("X-Internal-Secret", "roastrush-local-internal-dev")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"sku-prod-02\",\"quantity\":9999}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_OUT_OF_STOCK"));

        mockMvc.perform(post("/api/v1/internal/catalog/release")
                        .header("X-Internal-Secret", "roastrush-local-internal-dev")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"sku-prod-02\",\"quantity\":2}"))
                .andExpect(status().isOk());
    }
}


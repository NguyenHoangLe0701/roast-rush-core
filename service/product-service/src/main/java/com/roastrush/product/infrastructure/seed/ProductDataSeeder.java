package com.roastrush.product.infrastructure.seed;

import com.roastrush.product.domain.entity.FlashSaleCampaignEntity;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.ProductEntity;
import com.roastrush.product.domain.entity.ProductSkuEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.RoastLevel;
import com.roastrush.product.domain.model.VoucherDiscountType;
import com.roastrush.product.domain.repository.FlashSaleCampaignRepository;
import com.roastrush.product.domain.repository.FlashSaleItemRepository;
import com.roastrush.product.domain.repository.ProductRepository;
import com.roastrush.product.domain.repository.ProductSkuRepository;
import com.roastrush.product.domain.repository.VoucherRepository;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductDataSeeder implements CommandLineRunner {

    public static final String FLASH_SALE_CAMPAIGN_ID = "camp-geisha-2026";

    private final ProductRepository productRepository;
    private final ProductSkuRepository productSkuRepository;
    private final FlashSaleCampaignRepository flashSaleCampaignRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;
    private final VoucherRepository voucherRepository;
    private final FlashSaleLuaEngine flashSaleLuaEngine;

    @Override
    public void run(String... args) {
        if (productRepository.count() == 0) {
            productRepository.saveAll(List.of(
                    ProductEntity.builder()
                            .id("prod-01")
                            .name("Panama Boquete Hacienda Geisha")
                            .slug("panama-boquete-hacienda-geisha")
                            .originCountry("Panama")
                            .region("Boquete Highlands")
                            .varietal("Green-Tip Geisha")
                            .altitudeMasl("1,850m - 1,950m")
                            .cuppingScore(91.5)
                            .roastLevel(RoastLevel.LIGHT)
                            .processMethod(ProcessMethod.WASHED)
                            .skuCode("PNM-GEISHA-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(1250000L)
                            .availableStock(24)
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-02")
                            .name("Ethiopia Alo Village Anaerobic 96h")
                            .slug("ethiopia-alo-village-anaerobic")
                            .originCountry("Ethiopia")
                            .region("Sidama Bensa")
                            .varietal("74158 Heirloom")
                            .altitudeMasl("2,300m - 2,420m")
                            .cuppingScore(89.2)
                            .roastLevel(RoastLevel.LIGHT)
                            .processMethod(ProcessMethod.ANAEROBIC_FERMENTATION)
                            .skuCode("ETH-ALO-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(680000L)
                            .availableStock(35)
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-03")
                            .name("Colombia Cauca Double Anaerobic")
                            .slug("colombia-cauca-double-anaerobic")
                            .originCountry("Colombia")
                            .region("Cauca Inza")
                            .varietal("Pink Bourbon")
                            .altitudeMasl("1,900m")
                            .cuppingScore(88.6)
                            .roastLevel(RoastLevel.MEDIUM_LIGHT)
                            .processMethod(ProcessMethod.ANAEROBIC_FERMENTATION)
                            .skuCode("COL-CAUCA-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(560000L)
                            .availableStock(42)
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-04")
                            .name("Vietnam Cầu Đất Yellow Bourbon")
                            .slug("vietnam-cau-dat-yellow-bourbon")
                            .originCountry("Vietnam")
                            .region("Cầu Đất, Đà Lạt")
                            .varietal("Yellow Bourbon")
                            .altitudeMasl("1,650m")
                            .cuppingScore(86.4)
                            .roastLevel(RoastLevel.MEDIUM)
                            .processMethod(ProcessMethod.HONEY)
                            .skuCode("VNM-CAUDAT-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(340000L)
                            .availableStock(60)
                            .active(true)
                            .build()
            ));
        }

        if (productSkuRepository.count() == 0) {
            List<ProductEntity> products = productRepository.findAll();
            for (ProductEntity p : products) {
                productSkuRepository.saveAll(List.of(
                        ProductSkuEntity.builder()
                                .id("sku-" + p.getId())
                                .productId(p.getId())
                                .skuCode(p.getSkuCode())
                                .weightGrams(250)
                                .grindOption("WHOLE_BEAN")
                                .basePriceVnd(p.getBasePriceVnd())
                                .availableStock(p.getAvailableStock())
                                .reservedStock(0)
                                .active(true)
                                .build(),
                        ProductSkuEntity.builder()
                                .id("sku-" + p.getId() + "-500")
                                .productId(p.getId())
                                .skuCode(p.getSkuCode().replace("250G", "500G").replace("-WB", "-V60"))
                                .weightGrams(500)
                                .grindOption("POUR_OVER_V60")
                                .basePriceVnd(Math.round(p.getBasePriceVnd() * 1.9))
                                .availableStock(Math.max(5, p.getAvailableStock() / 2))
                                .reservedStock(0)
                                .active(true)
                                .build(),
                        ProductSkuEntity.builder()
                                .id("sku-" + p.getId() + "-1000")
                                .productId(p.getId())
                                .skuCode(p.getSkuCode().replace("250G", "1KG"))
                                .weightGrams(1000)
                                .grindOption("ESPRESSO")
                                .basePriceVnd(Math.round(p.getBasePriceVnd() * 3.6))
                                .availableStock(Math.max(3, p.getAvailableStock() / 3))
                                .reservedStock(0)
                                .active(true)
                                .build()
                ));
            }
        }

        if (flashSaleCampaignRepository.count() == 0) {
            ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
            ZonedDateTime now = ZonedDateTime.now(zone);
            flashSaleCampaignRepository.save(FlashSaleCampaignEntity.builder()
                    .id(FLASH_SALE_CAMPAIGN_ID)
                    .title("LIMITED MICRO-LOT ROAST DROP — WINTER 2026")
                    .bannerUrl("https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1400&q=80")
                    .startTime(now.toLocalDate().atStartOfDay(zone).toInstant())
                    .endTime(now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant())
                    .status("ACTIVE")
                    .build());
        }

        if (flashSaleItemRepository.count() == 0) {
            List<FlashSaleItemEntity> fsItems = flashSaleItemRepository.saveAll(List.of(
                    FlashSaleItemEntity.builder()
                            .id("fs-item-01")
                            .campaignId(FLASH_SALE_CAMPAIGN_ID)
                            .productId("prod-01")
                            .productName("Panama Boquete Hacienda Geisha (SCA 91.5)")
                            .skuCode("PNM-GEISHA-250G-WB")
                            .originalPriceVnd(1450000L)
                            .salePriceVnd(890000L)
                            .totalAllocatedStock(30)
                            .remainingStock(7)
                            .soldQuantity(23)
                            .maxPerCustomer(2)
                            .build(),
                    FlashSaleItemEntity.builder()
                            .id("fs-item-02")
                            .campaignId(FLASH_SALE_CAMPAIGN_ID)
                            .productId("prod-02")
                            .productName("Ethiopia Alo Village Anaerobic 96h (SCA 89.2)")
                            .skuCode("ETH-ALO-250G-WB")
                            .originalPriceVnd(680000L)
                            .salePriceVnd(449000L)
                            .totalAllocatedStock(50)
                            .remainingStock(14)
                            .soldQuantity(36)
                            .maxPerCustomer(2)
                            .build(),
                    FlashSaleItemEntity.builder()
                            .id("fs-item-03")
                            .campaignId(FLASH_SALE_CAMPAIGN_ID)
                            .productId("prod-04")
                            .productName("Vietnam Cầu Đất Yellow Bourbon Carbonic (SCA 87.5)")
                            .skuCode("VNM-CAUDAT-250G-WB")
                            .originalPriceVnd(420000L)
                            .salePriceVnd(269000L)
                            .totalAllocatedStock(80)
                            .remainingStock(3)
                            .soldQuantity(77)
                            .maxPerCustomer(3)
                            .build()
            ));
            fsItems.forEach(item ->
                    flashSaleLuaEngine.warmupStock(item.getId(), item.getRemainingStock(), item.getMaxPerCustomer())
            );
        }

        if (voucherRepository.count() == 0) {
            voucherRepository.saveAll(List.of(
                    VoucherEntity.builder()
                            .code("ROAST50K")
                            .description("Giảm trực tiếp 50.000₫ cho đơn từ 500.000₫")
                            .discountType(VoucherDiscountType.FIXED)
                            .discountValue(50000L)
                            .minOrderVnd(500000L)
                            .build(),
                    VoucherEntity.builder()
                            .code("GEISHA10")
                            .description("Giảm 10% giá trị đơn hàng (Đơn từ 1.000.000₫)")
                            .discountType(VoucherDiscountType.PERCENT)
                            .discountValue(10L)
                            .minOrderVnd(1000000L)
                            .build(),
                    VoucherEntity.builder()
                            .code("NEWMEMBER")
                            .description("Ưu đãi thành viên mới giảm 30.000₫ (Đơn từ 300.000₫)")
                            .discountType(VoucherDiscountType.FIXED)
                            .discountValue(30000L)
                            .minOrderVnd(300000L)
                            .build()
            ));
        }

        log.info("ProductDataSeeder initialized specialty coffee catalog, flash sale items, and vouchers.");
    }
}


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
import com.roastrush.product.infrastructure.cache.ProductCatalogCacheService;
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
    private final ProductCatalogCacheService catalogCacheService;

    @Override
    public void run(String... args) {
        List<ProductEntity> seedProducts = List.of(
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
                            .shortDescription("Micro-lot Geisha thượng hạng từ cao nguyên Boquete với hương hoa nhài, cam Bergamot và trà trắng thanh khiết.")
                            .tastingNotesCsv("Hoa nhài, Cam Bergamot, Đào trắng, Mật ong")
                            .thumbnailUrl("/images/products/panama-geisha.jpg")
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
                            .shortDescription("Lên men yếm khí 96 giờ ở độ cao 2,300m+, bùng nổ hương trái cây nhiệt đới, xoài chín và hoa trắng.")
                            .tastingNotesCsv("Xoài chín, Dâu tây rừng, Hoa trắng, Mơ khô")
                            .thumbnailUrl("/images/products/ethiopia-alo.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-03")
                            .name("Colombia Cauca Pink Bourbon")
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
                            .shortDescription("Giống Pink Bourbon quý hiếm vùng Cauca với vị chua ngọt cân bằng như mâm xôi đỏ, bưởi hồng và đường mía.")
                            .tastingNotesCsv("Bưởi hồng, Mâm xôi, Đường mía, Hoa dâm bụt")
                            .thumbnailUrl("/images/products/colombia-bourbon.jpg")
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
                            .shortDescription("Arabica Cầu Đất sơ chế Honey mang độ ngọt mật ong rừng, hạt hạnh nhân nướng và hậu vị cacao dịu nhẹ.")
                            .tastingNotesCsv("Mật ong rừng, Cam vàng, Hạnh nhân, Cacao")
                            .thumbnailUrl("/images/products/vietnam-caudat.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-05")
                            .name("RoastRush Dark Espresso House Blend")
                            .slug("roastrush-dark-espresso-house-blend")
                            .originCountry("Brazil & Vietnam")
                            .region("Cerrado & Cầu Đất")
                            .varietal("Catimor & Bourbon")
                            .altitudeMasl("1,200m - 1,650m")
                            .cuppingScore(85.5)
                            .roastLevel(RoastLevel.DARK)
                            .processMethod(ProcessMethod.NATURAL)
                            .skuCode("ESP-HOUSE-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(310000L)
                            .availableStock(75)
                            .shortDescription("Phối trộn chuyên biệt cho máy Espresso & pha Phin, lớp crema dày mịn cùng hương socola đen và caramel.")
                            .tastingNotesCsv("Socola đen 75%, Caramel, Hạt phỉ, Hậu vị ngọt")
                            .thumbnailUrl("/images/products/espresso-blend.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-06")
                            .name("Bộ Hộp Drip Bag Discovery (10 Túi Lọc)")
                            .slug("specialty-drip-bag-discovery-box")
                            .originCountry("Ethiopia & Colombia")
                            .region("Multi-Origin Micro-lots")
                            .varietal("Heirloom & Caturra")
                            .altitudeMasl("1,800m - 2,200m")
                            .cuppingScore(87.8)
                            .roastLevel(RoastLevel.MEDIUM_LIGHT)
                            .processMethod(ProcessMethod.WASHED)
                            .skuCode("DRIP-BOX-10S")
                            .weightGrams(150)
                            .basePriceVnd(290000L)
                            .availableStock(55)
                            .shortDescription("Hộp 10 túi cà phê phin giấy tiện lợi xay mới đóng khí Nitơ, thưởng thức Specialty Coffee chuẩn quán chỉ trong 2 phút.")
                            .tastingNotesCsv("Vỏ cam, Trà đen, Socola sữa, Đường nâu")
                            .thumbnailUrl("/images/products/coldbrew-drip-set.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-07")
                            .name("Kenya Nyeri Karatina AA Top")
                            .slug("kenya-nyeri-karatina-aa-top")
                            .originCountry("Kenya")
                            .region("Nyeri Highlands")
                            .varietal("SL28 & SL34")
                            .altitudeMasl("1,800m - 1,950m")
                            .cuppingScore(90.1)
                            .roastLevel(RoastLevel.LIGHT)
                            .processMethod(ProcessMethod.WASHED)
                            .skuCode("KEN-NYERI-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(620000L)
                            .availableStock(28)
                            .shortDescription("Cà phê Kenya AA vùng núi lửa Nyeri nổi bật với độ chua mọng nước của lý chua đen, bưởi đỏ và hương rượu vang.")
                            .tastingNotesCsv("Lý chua đen, Bưởi đỏ, Mật mía, Hậu vị vang")
                            .thumbnailUrl("/images/products/panama-geisha.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-08")
                            .name("Guatemala Antigua Pastores")
                            .slug("guatemala-antigua-pastores")
                            .originCountry("Guatemala")
                            .region("Antigua Valley")
                            .varietal("Red Bourbon")
                            .altitudeMasl("1,550m - 1,700m")
                            .cuppingScore(87.6)
                            .roastLevel(RoastLevel.MEDIUM_DARK)
                            .processMethod(ProcessMethod.WASHED)
                            .skuCode("GTM-ANTIGUA-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(430000L)
                            .availableStock(40)
                            .shortDescription("Trồng trên đất tro núi lửa Antigua, hương vị trầm ấm của kẹo bơ cứng, táo đỏ nướng và gia vị quế nhẹ.")
                            .tastingNotesCsv("Kẹo bơ cứng, Táo đỏ, Socola sữa, Quế nhẹ")
                            .thumbnailUrl("/images/products/espresso-blend.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-09")
                            .name("Cold Brew Concentrate Ethiopia 500ml")
                            .slug("cold-brew-concentrate-ethiopia-500ml")
                            .originCountry("Ethiopia")
                            .region("Yirgacheffe Kochere")
                            .varietal("Ethiopian Heirloom")
                            .altitudeMasl("2,050m")
                            .cuppingScore(88.4)
                            .roastLevel(RoastLevel.MEDIUM_LIGHT)
                            .processMethod(ProcessMethod.NATURAL)
                            .skuCode("CB-ETH-500ML")
                            .weightGrams(500)
                            .basePriceVnd(245000L)
                            .availableStock(32)
                            .shortDescription("Chai cốt Cold Brew ủ lạnh 18 giờ từ hạt Yirgacheffe Natural, pha được 8–10 ly cùng đá hoặc sữa yến mạch.")
                            .tastingNotesCsv("Việt quất, Hoa oải hương, Mật ong, Mát lành")
                            .thumbnailUrl("/images/products/coldbrew-drip-set.jpg")
                            .active(true)
                            .build(),
                    ProductEntity.builder()
                            .id("prod-10")
                            .name("Colombia Huila Decaf (Swiss Water)")
                            .slug("colombia-huila-decaf-swiss-water")
                            .originCountry("Colombia")
                            .region("Huila Pitalito")
                            .varietal("Castillo & Caturra")
                            .altitudeMasl("1,700m")
                            .cuppingScore(86.2)
                            .roastLevel(RoastLevel.MEDIUM)
                            .processMethod(ProcessMethod.WASHED)
                            .skuCode("COL-DECAF-250G-WB")
                            .weightGrams(250)
                            .basePriceVnd(460000L)
                            .availableStock(38)
                            .shortDescription("Tách caffeine tự nhiên 99.9% bằng công nghệ nước Swiss Water, giữ trọn vị ngọt caramel và socola để uống cả buổi tối.")
                            .tastingNotesCsv("Caramel, Hạt dẻ, Socola sữa, Êm dịu")
                            .thumbnailUrl("/images/products/colombia-bourbon.jpg")
                            .active(true)
                            .build()
        );

        for (ProductEntity seed : seedProducts) {
            productRepository.findById(seed.getId()).ifPresentOrElse(existing -> {
                if (existing.getThumbnailUrl() != null
                        && existing.getThumbnailUrl().contains("photo-1559056199-641a0ac8b55e")) {
                    existing.setThumbnailUrl(seed.getThumbnailUrl());
                    existing.setShortDescription(seed.getShortDescription());
                    existing.setTastingNotesCsv(seed.getTastingNotesCsv());
                    productRepository.save(existing);
                }
            }, () -> productRepository.save(seed));
        }

        List<ProductEntity> products = productRepository.findAll();
        for (ProductEntity p : products) {
            if (!productSkuRepository.findByProductIdOrderByWeightGramsAsc(p.getId()).isEmpty()) {
                continue;
            }
            String baseSku = p.getSkuCode();
            String sku500 = baseSku.contains("250G")
                    ? baseSku.replace("250G", "500G").replace("-WB", "-V60")
                    : baseSku + "-500G";
            String sku1000 = baseSku.contains("250G")
                    ? baseSku.replace("250G", "1KG")
                    : baseSku + "-1KG";
            productSkuRepository.saveAll(List.of(
                    ProductSkuEntity.builder()
                            .id("sku-" + p.getId())
                            .productId(p.getId())
                            .skuCode(baseSku)
                            .weightGrams(p.getWeightGrams())
                            .grindOption("WHOLE_BEAN")
                            .basePriceVnd(p.getBasePriceVnd())
                            .availableStock(p.getAvailableStock())
                            .reservedStock(0)
                            .active(true)
                            .build(),
                    ProductSkuEntity.builder()
                            .id("sku-" + p.getId() + "-500")
                            .productId(p.getId())
                            .skuCode(sku500)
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
                            .skuCode(sku1000)
                            .weightGrams(1000)
                            .grindOption("ESPRESSO")
                            .basePriceVnd(Math.round(p.getBasePriceVnd() * 3.6))
                            .availableStock(Math.max(3, p.getAvailableStock() / 3))
                            .reservedStock(0)
                            .active(true)
                            .build()
            ));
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

        catalogCacheService.evictCatalogCache();
        log.info("ProductDataSeeder initialized specialty coffee catalog, flash sale items, and vouchers.");
    }
}


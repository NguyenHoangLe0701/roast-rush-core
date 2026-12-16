package com.roastrush.product.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.product.application.dto.*;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.ProductEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.ProductErrorCode;
import com.roastrush.product.domain.model.RoastLevel;
import com.roastrush.product.domain.model.VoucherDiscountType;
import com.roastrush.product.domain.repository.FlashSaleItemRepository;
import com.roastrush.product.domain.repository.ProductRepository;
import com.roastrush.product.domain.repository.VoucherRepository;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductFlashSaleService {

    private final ProductRepository productRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;
    private final VoucherRepository voucherRepository;
    private final FlashSaleLuaEngine luaEngine;

    @Transactional(readOnly = true)
    public List<ProductDto> listProducts() {
        return productRepository.findAll().stream().map(ProductDto::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductDto getProductBySlug(String slug) {
        return ProductDto.from(productRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND)));
    }

    @Transactional
    public ProductDto createProduct(CreateProductRequest req) {
        String id = "prod-" + UUID.randomUUID().toString().substring(0, 8);
        String cleanSlug = req.getName().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");

        ProductEntity entity = ProductEntity.builder()
                .id(id)
                .name(req.getName().trim())
                .slug(cleanSlug + "-" + id.substring(5))
                .originCountry(req.getOriginCountry().trim())
                .region(req.getRegion().trim())
                .varietal(StringUtils.hasText(req.getVarietal()) ? req.getVarietal().trim() : "Typica")
                .altitudeMasl(StringUtils.hasText(req.getAltitudeMasl()) ? req.getAltitudeMasl().trim() : "1,600m")
                .cuppingScore(req.getCuppingScore() > 0 ? req.getCuppingScore() : 86.0)
                .roastLevel(req.getRoastLevel() != null ? req.getRoastLevel() : RoastLevel.LIGHT)
                .processMethod(req.getProcessMethod() != null ? req.getProcessMethod() : ProcessMethod.WASHED)
                .skuCode(req.getSkuCode().trim().toUpperCase(Locale.ROOT))
                .weightGrams(250)
                .basePriceVnd(req.getBasePriceVnd())
                .availableStock(req.getAvailableStock())
                .shortDescription(StringUtils.hasText(req.getShortDescription())
                        ? req.getShortDescription().trim()
                        : "Cà phê đặc sản rang mộc mới mỗi tuần chuẩn SCA 85+.")
                .thumbnailUrl(StringUtils.hasText(req.getThumbnailUrl())
                        ? req.getThumbnailUrl().trim()
                        : "https://images.unsplash.com/photo-1559056199-641a0ac8b55e?auto=format&fit=crop&w=900&q=85")
                .tastingNotesCsv(req.getTastingNotes() != null && !req.getTastingNotes().isEmpty()
                        ? String.join(",", req.getTastingNotes())
                        : "Floral,Sweet Citrus")
                .active(true)
                .build();
        return ProductDto.from(productRepository.save(entity));
    }

    @Transactional
    public ProductDto updateProduct(String productId, UpdateProductRequest req) {
        ProductEntity entity = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));

        if (StringUtils.hasText(req.getName())) entity.setName(req.getName().trim());
        if (StringUtils.hasText(req.getOriginCountry())) entity.setOriginCountry(req.getOriginCountry().trim());
        if (StringUtils.hasText(req.getRegion())) entity.setRegion(req.getRegion().trim());
        if (StringUtils.hasText(req.getVarietal())) entity.setVarietal(req.getVarietal().trim());
        if (StringUtils.hasText(req.getAltitudeMasl())) entity.setAltitudeMasl(req.getAltitudeMasl().trim());
        if (req.getCuppingScore() != null && req.getCuppingScore() > 0) entity.setCuppingScore(req.getCuppingScore());
        if (req.getRoastLevel() != null) entity.setRoastLevel(req.getRoastLevel());
        if (req.getProcessMethod() != null) entity.setProcessMethod(req.getProcessMethod());
        if (req.getBasePriceVnd() != null && req.getBasePriceVnd() > 0) entity.setBasePriceVnd(req.getBasePriceVnd());
        if (req.getAvailableStock() != null && req.getAvailableStock() >= 0) entity.setAvailableStock(req.getAvailableStock());
        if (req.getActive() != null) entity.setActive(req.getActive());
        if (req.getShortDescription() != null) entity.setShortDescription(req.getShortDescription().trim());
        if (req.getTastingNotes() != null && !req.getTastingNotes().isEmpty()) {
            entity.setTastingNotesCsv(String.join(",", req.getTastingNotes()));
        }

        return ProductDto.from(productRepository.save(entity));
    }

    @Transactional
    public ProductDto updateProductStock(String productId, int availableStock) {
        ProductEntity entity = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        entity.setAvailableStock(availableStock);
        return ProductDto.from(productRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<FlashSaleItemEntity> listFlashSaleItems() {
        return flashSaleItemRepository.findAll();
    }

    /**
     * Builds the active campaign in the shape the storefront expects (FlashSaleCampaign).
     * Window = today in Asia/Ho_Chi_Minh; serverCurrentTime lets the client avoid local clock skew.
     */
    @Transactional(readOnly = true)
    public FlashSaleCampaignDto getActiveCampaign() {
        List<FlashSaleItemEntity> items = flashSaleItemRepository.findAll();
        java.time.ZoneId zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(zone);
        String campaignId = items.isEmpty() ? "camp-empty" : items.get(0).getCampaignId();

        java.util.Map<String, String> thumbs = new java.util.HashMap<>();
        productRepository.findAll().forEach(p -> thumbs.put(p.getId(), p.getThumbnailUrl()));

        return FlashSaleCampaignDto.builder()
                .id(campaignId)
                .title("LIMITED MICRO-LOT ROAST DROP — WINTER 2026")
                .bannerUrl("https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1400&q=80")
                .startTime(now.toLocalDate().atStartOfDay(zone).toInstant().toString())
                .endTime(now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toString())
                .status(items.isEmpty() ? "ENDED" : "ACTIVE")
                .serverCurrentTime(now.toInstant().toString())
                .items(items.stream()
                        .filter(i -> campaignId.equals(i.getCampaignId()))
                        .map(i -> FlashSaleCampaignDto.ItemDto.from(i, thumbs.get(i.getProductId())))
                        .toList())
                .build();
    }

    @Transactional
    public FlashSaleItemEntity addFlashSaleItem(String campaignId, CreateFlashSaleItemRequest req) {
        ProductEntity product = productRepository.findById(req.getProductId())
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));

        FlashSaleItemEntity item = FlashSaleItemEntity.builder()
                .id("fs-item-" + UUID.randomUUID().toString().substring(0, 6))
                .campaignId(campaignId)
                .productId(product.getId())
                .productName(product.getName())
                .skuCode(product.getSkuCode())
                .originalPriceVnd(product.getBasePriceVnd())
                .salePriceVnd(req.getSalePriceVnd())
                .totalAllocatedStock(req.getTotalAllocatedStock())
                .remainingStock(req.getTotalAllocatedStock())
                .soldQuantity(0)
                .maxPerCustomer(req.getMaxPerCustomer())
                .build();
        FlashSaleItemEntity saved = flashSaleItemRepository.save(item);
        luaEngine.warmupStock(saved.getId(), saved.getRemainingStock(), saved.getMaxPerCustomer());
        return saved;
    }

    @Transactional
    public FlashSaleItemEntity updateFlashSaleItem(String itemId, UpdateFlashSaleItemRequest req) {
        FlashSaleItemEntity item = flashSaleItemRepository.findById(itemId)
                .orElseThrow(() -> new AppException(ProductErrorCode.FLASH_SALE_ITEM_NOT_FOUND));

        if (req.getSalePriceVnd() != null && req.getSalePriceVnd() > 0) item.setSalePriceVnd(req.getSalePriceVnd());
        if (req.getMaxPerCustomer() != null && req.getMaxPerCustomer() > 0) item.setMaxPerCustomer(req.getMaxPerCustomer());
        if (req.getRemainingStock() != null && req.getRemainingStock() >= 0) {
            item.setRemainingStock(req.getRemainingStock());
            if (req.getRemainingStock() > item.getTotalAllocatedStock()) {
                item.setTotalAllocatedStock(req.getRemainingStock());
            }
        }
        FlashSaleItemEntity saved = flashSaleItemRepository.save(item);
        luaEngine.warmupStock(saved.getId(), saved.getRemainingStock(), saved.getMaxPerCustomer());
        return saved;
    }

    @Transactional
    public FlashSaleActionResponse reserveFlashSaleStock(ReserveFlashSaleRequest request) {
        FlashSaleItemEntity item = flashSaleItemRepository.findById(request.getFlashSaleItemId())
                .orElseThrow(() -> new AppException(ProductErrorCode.FLASH_SALE_ITEM_NOT_FOUND));

        long result = luaEngine.reserveStockAtomically(
                item.getId(), request.getUserId(), request.getQuantity(), item.getMaxPerCustomer()
        );
        if (result == -1L) throw new AppException(ProductErrorCode.FLASH_SALE_SOLD_OUT);
        if (result == -2L) throw new AppException(ProductErrorCode.FLASH_SALE_QUOTA_EXCEEDED);

        int updatedRows = flashSaleItemRepository.decrementStockAtomically(item.getId(), request.getQuantity());
        if (updatedRows == 0) {
            luaEngine.releaseStockAtomically(item.getId(), request.getUserId(), request.getQuantity());
            throw new AppException(ProductErrorCode.FLASH_SALE_SOLD_OUT);
        }

        int remaining = luaEngine.getRemainingStock(item.getId());
        FlashSaleItemEntity refreshed = flashSaleItemRepository.findById(item.getId()).orElse(item);
        return FlashSaleActionResponse.builder()
                .flashSaleItemId(item.getId())
                .remainingStock(remaining)
                .soldQuantity(refreshed.getSoldQuantity())
                .status("RESERVED")
                .build();
    }

    @Transactional
    public FlashSaleActionResponse releaseFlashSaleStock(ReleaseFlashSaleRequest request) {
        FlashSaleItemEntity item = flashSaleItemRepository.findById(request.getFlashSaleItemId())
                .orElseThrow(() -> new AppException(ProductErrorCode.FLASH_SALE_ITEM_NOT_FOUND));

        int remaining = luaEngine.releaseStockAtomically(item.getId(), request.getUserId(), request.getQuantity());
        flashSaleItemRepository.incrementStockAtomically(item.getId(), request.getQuantity());
        FlashSaleItemEntity refreshed = flashSaleItemRepository.findById(item.getId()).orElse(item);

        return FlashSaleActionResponse.builder()
                .flashSaleItemId(item.getId())
                .remainingStock(remaining)
                .soldQuantity(refreshed.getSoldQuantity())
                .status("RELEASED")
                .build();
    }

    @Transactional(readOnly = true)
    public int warmupRedisCampaign(String campaignId) {
        List<FlashSaleItemEntity> items = flashSaleItemRepository.findByCampaignId(campaignId);
        items.forEach(item -> luaEngine.warmupStock(item.getId(), item.getRemainingStock(), item.getMaxPerCustomer()));
        return items.size();
    }

    @Transactional(readOnly = true)
    public List<VoucherEntity> listVouchers() {
        return voucherRepository.findAll();
    }

    @Transactional
    public VoucherEntity createVoucher(CreateVoucherRequest req) {
        VoucherEntity voucher = VoucherEntity.builder()
                .code(req.getCode().trim().toUpperCase(Locale.ROOT))
                .description(req.getDescription().trim())
                .discountType(req.getDiscountType())
                .discountValue(req.getDiscountValue())
                .minOrderVnd(req.getMinOrderVnd())
                .build();
        return voucherRepository.save(voucher);
    }

    @Transactional
    public void deleteVoucher(String code) {
        String upper = code.trim().toUpperCase(Locale.ROOT);
        if (!voucherRepository.existsById(upper)) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID);
        }
        voucherRepository.deleteById(upper);
    }

    @Transactional(readOnly = true)
    public ValidateVoucherResponse validateVoucher(ValidateVoucherRequest request) {
        String codeUpper = request.getCode().trim().toUpperCase(Locale.ROOT);
        VoucherEntity voucher = voucherRepository.findById(codeUpper)
                .orElseThrow(() -> new AppException(ProductErrorCode.VOUCHER_INVALID));

        if (request.getOrderSubtotalVnd() < voucher.getMinOrderVnd()) {
            throw new AppException(
                    ProductErrorCode.VOUCHER_INVALID,
                    "Đơn hàng chưa đạt giá trị tối thiểu " + voucher.getMinOrderVnd() + "₫ cho mã " + codeUpper
            );
        }

        long discount = voucher.getDiscountType() == VoucherDiscountType.PERCENT
                ? Math.round(request.getOrderSubtotalVnd() * (voucher.getDiscountValue() / 100.0))
                : voucher.getDiscountValue();

        return ValidateVoucherResponse.builder()
                .code(voucher.getCode())
                .valid(true)
                .discountAmountVnd(discount)
                .description(voucher.getDescription())
                .build();
    }

    @Transactional(readOnly = true)
    public PricingQuoteResponse quoteOrderPricing(PricingQuoteRequest request) {
        java.util.List<PricingQuoteResponse.QuotedLine> quotedLines = new java.util.ArrayList<>();
        long subtotal = 0L;

        for (PricingQuoteRequest.LineInput line : request.getItems()) {
            int qty = Math.max(1, line.getQuantity());
            int weightGrams = line.getWeightGrams() != null && line.getWeightGrams() > 0
                    ? line.getWeightGrams()
                    : 250;

            if (StringUtils.hasText(line.getFlashSaleItemId())) {
                FlashSaleItemEntity fs = flashSaleItemRepository.findById(line.getFlashSaleItemId())
                        .orElseThrow(() -> new AppException(ProductErrorCode.FLASH_SALE_ITEM_NOT_FOUND));
                long unitPrice = fs.getSalePriceVnd();
                long lineTotal = unitPrice * qty;
                subtotal += lineTotal;
                quotedLines.add(PricingQuoteResponse.QuotedLine.builder()
                        .skuId(StringUtils.hasText(line.getSkuId()) ? line.getSkuId() : "sku-" + fs.getProductId())
                        .productId(fs.getProductId())
                        .productName(fs.getProductName())
                        .skuCode(fs.getSkuCode())
                        .weightGrams(250)
                        .quantity(qty)
                        .unitPriceVnd(unitPrice)
                        .subtotalVnd(lineTotal)
                        .flashSaleItemId(fs.getId())
                        .build());
            } else {
                ProductEntity product = resolveProductEntity(line.getSkuId(), line.getSkuCode());
                double weightMultiplier = weightGrams == 500 ? 1.9 : weightGrams == 1000 ? 3.6 : 1.0;
                long unitPrice = Math.round(product.getBasePriceVnd() * weightMultiplier);
                long lineTotal = unitPrice * qty;
                subtotal += lineTotal;
                quotedLines.add(PricingQuoteResponse.QuotedLine.builder()
                        .skuId(StringUtils.hasText(line.getSkuId()) ? line.getSkuId() : "sku-" + product.getId())
                        .productId(product.getId())
                        .productName(product.getName())
                        .skuCode(product.getSkuCode())
                        .weightGrams(weightGrams)
                        .quantity(qty)
                        .unitPriceVnd(unitPrice)
                        .subtotalVnd(lineTotal)
                        .flashSaleItemId(null)
                        .build());
            }
        }

        long discount = 0L;
        String appliedVoucher = null;
        if (StringUtils.hasText(request.getVoucherCode())) {
            ValidateVoucherResponse vRes = validateVoucher(ValidateVoucherRequest.builder()
                    .code(request.getVoucherCode())
                    .orderSubtotalVnd(subtotal)
                    .build());
            discount = Math.min(subtotal, vRes.getDiscountAmountVnd());
            appliedVoucher = vRes.getCode();
        }

        return PricingQuoteResponse.builder()
                .items(quotedLines)
                .subtotalAmountVnd(subtotal)
                .discountAmountVnd(discount)
                .appliedVoucherCode(appliedVoucher)
                .build();
    }

    @Transactional
    public ProductDto reserveCatalogStock(CatalogStockRequest request) {
        ProductEntity product = resolveProductEntity(request.getSkuId(), request.getSkuCode());
        int updated = productRepository.decrementStockAtomically(product.getId(), request.getQuantity());
        if (updated == 0) {
            throw new AppException(
                    ProductErrorCode.PRODUCT_OUT_OF_STOCK,
                    "Sản phẩm \"" + product.getName() + "\" không đủ số lượng tồn kho."
            );
        }
        return ProductDto.from(productRepository.findById(product.getId()).orElse(product));
    }

    @Transactional
    public ProductDto releaseCatalogStock(CatalogStockRequest request) {
        ProductEntity product = resolveProductEntity(request.getSkuId(), request.getSkuCode());
        productRepository.incrementStockAtomically(product.getId(), request.getQuantity());
        return ProductDto.from(productRepository.findById(product.getId()).orElse(product));
    }

    private ProductEntity resolveProductEntity(String skuId, String skuCode) {
        if (StringUtils.hasText(skuId)) {
            String candidateId = skuId.startsWith("sku-") ? skuId.substring(4) : skuId;
            var byId = productRepository.findById(candidateId);
            if (byId.isPresent()) return byId.get();
            var byRawId = productRepository.findById(skuId);
            if (byRawId.isPresent()) return byRawId.get();
            var bySkuFromId = productRepository.findBySkuCode(skuId.toUpperCase(Locale.ROOT));
            if (bySkuFromId.isPresent()) return bySkuFromId.get();
        }
        if (StringUtils.hasText(skuCode)) {
            var bySku = productRepository.findBySkuCode(skuCode.trim().toUpperCase(Locale.ROOT));
            if (bySku.isPresent()) return bySku.get();
        }
        throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND);
    }
}

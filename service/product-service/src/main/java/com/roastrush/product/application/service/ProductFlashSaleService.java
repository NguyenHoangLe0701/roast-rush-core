package com.roastrush.product.application.service;

import com.roastrush.common.dto.PageResponse;
import com.roastrush.common.exception.AppException;
import com.roastrush.product.application.dto.*;
import com.roastrush.product.domain.entity.FlashSaleCampaignEntity;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.ProductEntity;
import com.roastrush.product.domain.entity.ProductSkuEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import com.roastrush.product.domain.model.ProcessMethod;
import com.roastrush.product.domain.model.ProductErrorCode;
import com.roastrush.product.domain.model.RoastLevel;
import com.roastrush.product.domain.model.VoucherDiscountType;
import com.roastrush.product.domain.repository.FlashSaleCampaignRepository;
import com.roastrush.product.domain.repository.FlashSaleItemRepository;
import com.roastrush.product.domain.repository.ProductRepository;
import com.roastrush.product.domain.repository.ProductSkuRepository;
import com.roastrush.product.domain.repository.VoucherRepository;
import com.roastrush.product.infrastructure.cache.ProductCatalogCacheService;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductFlashSaleService {

    private final ProductRepository productRepository;
    private final ProductSkuRepository productSkuRepository;
    private final FlashSaleCampaignRepository flashSaleCampaignRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;
    private final VoucherRepository voucherRepository;
    private final FlashSaleLuaEngine luaEngine;
    private final ProductCatalogCacheService catalogCacheService;

    @Transactional(readOnly = true)
    public List<ProductDto> listProducts() {
        Optional<List<ProductDto>> cached = catalogCacheService.getCachedActiveProducts();
        if (cached.isPresent()) {
            return cached.get();
        }
        List<ProductDto> fresh = mapProductDtosWithSkus(productRepository.findByActiveTrue());
        catalogCacheService.cacheActiveProducts(fresh);
        return fresh;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDto> listAdminProductsPage(
            int page,
            int size,
            String keyword,
            Boolean active,
            Boolean lowStockOnly,
            String sortBy
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Sort sort = switch (sortBy != null ? sortBy.toUpperCase(Locale.ROOT) : "UPDATED_DESC") {
            case "PRICE_ASC" -> Sort.by(Sort.Direction.ASC, "basePriceVnd");
            case "PRICE_DESC" -> Sort.by(Sort.Direction.DESC, "basePriceVnd");
            case "STOCK_ASC" -> Sort.by(Sort.Direction.ASC, "availableStock");
            case "SCA_DESC" -> Sort.by(Sort.Direction.DESC, "cuppingScore");
            default -> Sort.by(Sort.Direction.DESC, "updatedAt");
        };
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        Specification<ProductEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (Boolean.TRUE.equals(lowStockOnly)) {
                predicates.add(cb.lessThan(root.get("availableStock"), 30));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("skuCode")), pattern),
                        cb.like(cb.lower(root.get("originCountry")), pattern),
                        cb.like(cb.lower(root.get("region")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ProductEntity> result = productRepository.findAll(spec, pageable);
        List<ProductDto> content = mapProductDtosWithSkus(result.getContent());
        return PageResponse.of(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public ProductDto getProductBySlug(String slug) {
        ProductEntity entity = productRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        return toProductDto(entity);
    }

    @Transactional
    public ProductDto createProduct(CreateProductRequest req) {
        String id = "prod-" + UUID.randomUUID().toString().substring(0, 8);
        String cleanSlug = req.getName().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        String skuCode = req.getSkuCode().trim().toUpperCase(Locale.ROOT);
        if (productSkuRepository.findBySkuCode(skuCode).isPresent()
                || productRepository.findBySkuCode(skuCode).isPresent()) {
            throw new AppException(ProductErrorCode.SKU_CODE_DUPLICATE);
        }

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
                .skuCode(skuCode)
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
                .category(StringUtils.hasText(req.getCategory()) ? req.getCategory().trim().toUpperCase(Locale.ROOT) : "SINGLE_ORIGIN")
                .supplierName(StringUtils.hasText(req.getSupplierName()) ? req.getSupplierName().trim() : "RoastRush Micro-Roastery")
                .active(true)
                .build();
        ProductEntity saved = productRepository.save(entity);

        ProductSkuEntity defaultSku = ProductSkuEntity.builder()
                .id("sku-" + id)
                .productId(id)
                .skuCode(skuCode)
                .weightGrams(250)
                .grindOption("WHOLE_BEAN")
                .basePriceVnd(req.getBasePriceVnd())
                .availableStock(req.getAvailableStock())
                .reservedStock(0)
                .active(true)
                .build();
        productSkuRepository.save(defaultSku);
        catalogCacheService.evictCatalogCache();

        return toProductDto(saved);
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
        if (StringUtils.hasText(req.getThumbnailUrl())) entity.setThumbnailUrl(req.getThumbnailUrl().trim());
        if (req.getTastingNotes() != null && !req.getTastingNotes().isEmpty()) {
            entity.setTastingNotesCsv(String.join(",", req.getTastingNotes()));
        }
        if (StringUtils.hasText(req.getCategory())) {
            entity.setCategory(req.getCategory().trim().toUpperCase(Locale.ROOT));
        }
        if (req.getSupplierName() != null) {
            entity.setSupplierName(StringUtils.hasText(req.getSupplierName()) ? req.getSupplierName().trim() : "RoastRush Micro-Roastery");
        }

        List<ProductSkuEntity> skus = productSkuRepository.findByProductIdAndActiveTrueOrderByWeightGramsAsc(productId);
        if (!skus.isEmpty()) {
            ProductSkuEntity primary = skus.get(0);
            if (req.getBasePriceVnd() != null && req.getBasePriceVnd() > 0) {
                primary.setBasePriceVnd(req.getBasePriceVnd());
            }
            if (req.getAvailableStock() != null && req.getAvailableStock() >= 0) {
                primary.setAvailableStock(req.getAvailableStock());
            }
            productSkuRepository.save(primary);
        }

        ProductDto dto = toProductDto(productRepository.save(entity));
        catalogCacheService.evictCatalogCache();
        return dto;
    }

    @Transactional
    public ProductDto updateProductStock(String productId, int availableStock) {
        ProductEntity entity = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        entity.setAvailableStock(availableStock);
        List<ProductSkuEntity> skus = productSkuRepository.findByProductIdAndActiveTrueOrderByWeightGramsAsc(productId);
        if (!skus.isEmpty()) {
            ProductSkuEntity primary = skus.get(0);
            primary.setAvailableStock(availableStock);
            productSkuRepository.save(primary);
        }
        ProductDto dto = toProductDto(productRepository.save(entity));
        catalogCacheService.evictCatalogCache();
        return dto;
    }

    @Transactional
    public ProductDto discontinueProduct(String productId) {
        ProductEntity entity = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        entity.setActive(false);
        ProductDto dto = toProductDto(productRepository.save(entity));
        catalogCacheService.evictCatalogCache();
        return dto;
    }

    @Transactional
    public ProductDto addProductSku(String productId, CreateProductSkuRequest req) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        String normalizedCode = req.getSkuCode().trim().toUpperCase(Locale.ROOT);
        if (productSkuRepository.findBySkuCode(normalizedCode).isPresent()) {
            throw new AppException(ProductErrorCode.SKU_CODE_DUPLICATE);
        }

        ProductSkuEntity sku = ProductSkuEntity.builder()
                .id("sku-" + UUID.randomUUID().toString().substring(0, 8))
                .productId(productId)
                .skuCode(normalizedCode)
                .weightGrams(req.getWeightGrams())
                .grindOption(StringUtils.hasText(req.getGrindOption()) ? req.getGrindOption().trim().toUpperCase(Locale.ROOT) : "WHOLE_BEAN")
                .basePriceVnd(req.getBasePriceVnd())
                .availableStock(req.getAvailableStock())
                .reservedStock(0)
                .active(true)
                .build();
        productSkuRepository.save(sku);
        syncProductSummaryFromSkus(product);
        catalogCacheService.evictCatalogCache();
        return toProductDto(product);
    }

    @Transactional
    public ProductDto updateProductSku(String productId, String skuId, UpdateProductSkuRequest req) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        ProductSkuEntity sku = productSkuRepository.findById(skuId)
                .filter(s -> productId.equals(s.getProductId()))
                .orElseThrow(() -> new AppException(ProductErrorCode.SKU_NOT_FOUND));

        if (req.getWeightGrams() != null && req.getWeightGrams() > 0) sku.setWeightGrams(req.getWeightGrams());
        if (StringUtils.hasText(req.getGrindOption())) sku.setGrindOption(req.getGrindOption().trim().toUpperCase(Locale.ROOT));
        if (req.getBasePriceVnd() != null && req.getBasePriceVnd() > 0) sku.setBasePriceVnd(req.getBasePriceVnd());
        if (req.getAvailableStock() != null && req.getAvailableStock() >= 0) sku.setAvailableStock(req.getAvailableStock());
        if (req.getActive() != null) sku.setActive(req.getActive());
        productSkuRepository.save(sku);
        syncProductSummaryFromSkus(product);
        catalogCacheService.evictCatalogCache();
        return toProductDto(product);
    }

    @Transactional
    public ProductDto deleteProductSku(String productId, String skuId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
        ProductSkuEntity sku = productSkuRepository.findById(skuId)
                .filter(s -> productId.equals(s.getProductId()))
                .orElseThrow(() -> new AppException(ProductErrorCode.SKU_NOT_FOUND));

        List<ProductSkuEntity> activeSkus = productSkuRepository.findByProductIdAndActiveTrueOrderByWeightGramsAsc(productId);
        if (sku.isActive() && activeSkus.size() <= 1) {
            throw new AppException(ProductErrorCode.SKU_CANNOT_DELETE_LAST);
        }

        productSkuRepository.delete(sku);
        productSkuRepository.flush();
        syncProductSummaryFromSkus(product);
        catalogCacheService.evictCatalogCache();
        return toProductDto(product);
    }

    @Transactional(readOnly = true)
    public List<FlashSaleItemEntity> listFlashSaleItems() {
        return flashSaleItemRepository.findAll();
    }

    /**
     * Builds the active campaign in the shape the storefront expects (FlashSaleCampaign).
     */
    @Transactional(readOnly = true)
    public FlashSaleCampaignDto getActiveCampaign() {
        Map<String, String> thumbs = new HashMap<>();
        productRepository.findAll().forEach(p -> thumbs.put(p.getId(), p.getThumbnailUrl()));
        Instant now = Instant.now();

        Optional<FlashSaleCampaignEntity> campaignOpt = flashSaleCampaignRepository
                .findFirstByStatusOrderByStartTimeDesc("ACTIVE")
                .or(() -> flashSaleCampaignRepository.findAllByOrderByStartTimeDesc().stream().findFirst());

        if (campaignOpt.isPresent()) {
            return toCampaignDto(campaignOpt.get(), thumbs, now);
        }

        List<FlashSaleItemEntity> items = flashSaleItemRepository.findAll();
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        ZonedDateTime zonedNow = ZonedDateTime.now(zone);
        String campaignId = items.isEmpty() ? "camp-empty" : items.get(0).getCampaignId();

        return FlashSaleCampaignDto.builder()
                .id(campaignId)
                .title("LIMITED MICRO-LOT ROAST DROP — WINTER 2026")
                .bannerUrl("https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1400&q=80")
                .startTime(zonedNow.toLocalDate().atStartOfDay(zone).toInstant().toString())
                .endTime(zonedNow.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toString())
                .status(items.isEmpty() ? "ENDED" : "ACTIVE")
                .serverCurrentTime(now.toString())
                .items(items.stream()
                        .filter(i -> campaignId.equals(i.getCampaignId()))
                        .map(i -> FlashSaleCampaignDto.ItemDto.from(i, thumbs.get(i.getProductId())))
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public List<FlashSaleCampaignDto> listAllCampaigns() {
        Map<String, String> thumbs = new HashMap<>();
        productRepository.findAll().forEach(p -> thumbs.put(p.getId(), p.getThumbnailUrl()));
        Instant now = Instant.now();
        return flashSaleCampaignRepository.findAllByOrderByStartTimeDesc().stream()
                .map(c -> toCampaignDto(c, thumbs, now))
                .toList();
    }

    @Transactional
    public FlashSaleCampaignDto createCampaign(CreateFlashSaleCampaignRequest req) {
        Instant start = parseInstantStrict(req.getStartTime());
        Instant end = parseInstantStrict(req.getEndTime());
        if (!end.isAfter(start)) {
            throw new AppException(ProductErrorCode.CAMPAIGN_INVALID_TIME_RANGE);
        }
        String status = normalizeCampaignStatus(req.getStatus(), "UPCOMING");
        String id = "camp-" + UUID.randomUUID().toString().substring(0, 8);
        FlashSaleCampaignEntity saved = flashSaleCampaignRepository.save(FlashSaleCampaignEntity.builder()
                .id(id)
                .title(req.getTitle().trim())
                .bannerUrl(StringUtils.hasText(req.getBannerUrl())
                        ? req.getBannerUrl().trim()
                        : "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1400&q=80")
                .startTime(start)
                .endTime(end)
                .status(status)
                .build());
        return toCampaignDto(saved, Map.of(), Instant.now());
    }

    @Transactional
    public FlashSaleCampaignDto updateCampaign(String campaignId, UpdateFlashSaleCampaignRequest req) {
        FlashSaleCampaignEntity campaign = flashSaleCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new AppException(ProductErrorCode.CAMPAIGN_NOT_FOUND));

        if (StringUtils.hasText(req.getTitle())) campaign.setTitle(req.getTitle().trim());
        if (StringUtils.hasText(req.getBannerUrl())) campaign.setBannerUrl(req.getBannerUrl().trim());
        if (StringUtils.hasText(req.getStartTime())) campaign.setStartTime(parseInstantStrict(req.getStartTime()));
        if (StringUtils.hasText(req.getEndTime())) campaign.setEndTime(parseInstantStrict(req.getEndTime()));
        if (!campaign.getEndTime().isAfter(campaign.getStartTime())) {
            throw new AppException(ProductErrorCode.CAMPAIGN_INVALID_TIME_RANGE);
        }
        if (StringUtils.hasText(req.getStatus())) {
            campaign.setStatus(normalizeCampaignStatus(req.getStatus(), campaign.getStatus()));
        }

        FlashSaleCampaignEntity saved = flashSaleCampaignRepository.save(campaign);
        Map<String, String> thumbs = new HashMap<>();
        productRepository.findAll().forEach(p -> thumbs.put(p.getId(), p.getThumbnailUrl()));
        return toCampaignDto(saved, thumbs, Instant.now());
    }

    @Transactional
    public void deleteFlashSaleItem(String itemId) {
        FlashSaleItemEntity item = flashSaleItemRepository.findById(itemId)
                .orElseThrow(() -> new AppException(ProductErrorCode.FLASH_SALE_ITEM_NOT_FOUND));
        luaEngine.warmupStock(itemId, 0, Math.max(1, item.getMaxPerCustomer()));
        flashSaleItemRepository.delete(item);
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
        Instant now = Instant.now();
        return voucherRepository.findAll().stream()
                .filter(VoucherEntity::isActive)
                .filter(v -> v.getStartsAt() == null || !now.isBefore(v.getStartsAt()))
                .filter(v -> v.getExpiresAt() == null || !now.isAfter(v.getExpiresAt()))
                .filter(v -> v.getUsageLimit() == null || v.getUsedCount() < v.getUsageLimit())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VoucherEntity> listAllVouchersAdmin() {
        return voucherRepository.findAll();
    }

    @Transactional
    public VoucherEntity createVoucher(CreateVoucherRequest req) {
        if (req.getStartsAt() != null && req.getExpiresAt() != null
                && !req.getExpiresAt().isAfter(req.getStartsAt())) {
            throw new AppException(ProductErrorCode.CAMPAIGN_INVALID_TIME_RANGE,
                    "Thời gian hết hạn Voucher phải sau thời gian bắt đầu.");
        }
        VoucherEntity voucher = VoucherEntity.builder()
                .code(req.getCode().trim().toUpperCase(Locale.ROOT))
                .description(req.getDescription().trim())
                .discountType(req.getDiscountType())
                .discountValue(req.getDiscountValue())
                .minOrderVnd(req.getMinOrderVnd())
                .maxDiscountVnd(req.getMaxDiscountVnd() != null && req.getMaxDiscountVnd() > 0
                        ? req.getMaxDiscountVnd()
                        : null)
                .usageLimit(req.getUsageLimit() != null && req.getUsageLimit() > 0
                        ? req.getUsageLimit()
                        : null)
                .usedCount(0)
                .startsAt(req.getStartsAt())
                .expiresAt(req.getExpiresAt())
                .active(req.getActive() == null || req.getActive())
                .build();
        return voucherRepository.save(voucher);
    }

    @Transactional
    public VoucherEntity updateVoucher(String code, UpdateVoucherRequest req) {
        String codeUpper = code.trim().toUpperCase(Locale.ROOT);
        VoucherEntity voucher = voucherRepository.findById(codeUpper)
                .orElseThrow(() -> new AppException(ProductErrorCode.VOUCHER_INVALID));
        Instant nextStart = req.getStartsAt() != null ? req.getStartsAt() : voucher.getStartsAt();
        Instant nextEnd = req.getExpiresAt() != null ? req.getExpiresAt() : voucher.getExpiresAt();
        if (nextStart != null && nextEnd != null && !nextEnd.isAfter(nextStart)) {
            throw new AppException(ProductErrorCode.CAMPAIGN_INVALID_TIME_RANGE,
                    "Thời gian hết hạn Voucher phải sau thời gian bắt đầu.");
        }
        if (StringUtils.hasText(req.getDescription())) {
            voucher.setDescription(req.getDescription().trim());
        }
        if (req.getDiscountType() != null) {
            voucher.setDiscountType(req.getDiscountType());
        }
        if (req.getDiscountValue() != null) {
            voucher.setDiscountValue(req.getDiscountValue());
        }
        if (req.getMinOrderVnd() != null) {
            voucher.setMinOrderVnd(req.getMinOrderVnd());
        }
        voucher.setMaxDiscountVnd(req.getMaxDiscountVnd() != null && req.getMaxDiscountVnd() > 0
                ? req.getMaxDiscountVnd()
                : null);
        voucher.setUsageLimit(req.getUsageLimit() != null && req.getUsageLimit() > 0
                ? req.getUsageLimit()
                : null);
        voucher.setStartsAt(req.getStartsAt());
        voucher.setExpiresAt(req.getExpiresAt());
        if (req.getActive() != null) {
            voucher.setActive(req.getActive());
        }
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

        Instant now = Instant.now();
        if (!voucher.isActive()) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " hiện đang tạm ngưng.");
        }
        if (voucher.getStartsAt() != null && now.isBefore(voucher.getStartsAt())) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " chưa đến thời gian áp dụng.");
        }
        if (voucher.getExpiresAt() != null && now.isAfter(voucher.getExpiresAt())) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " đã hết hạn sử dụng.");
        }
        if (voucher.getUsageLimit() != null && voucher.getUsedCount() >= voucher.getUsageLimit()) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " đã hết lượt sử dụng.");
        }
        if (request.getOrderSubtotalVnd() < voucher.getMinOrderVnd()) {
            throw new AppException(
                    ProductErrorCode.VOUCHER_INVALID,
                    "Đơn hàng chưa đạt giá trị tối thiểu " + voucher.getMinOrderVnd() + "₫ cho mã " + codeUpper
            );
        }

        long discount;
        if (voucher.getDiscountType() == VoucherDiscountType.PERCENT) {
            long rawPercent = Math.round(request.getOrderSubtotalVnd() * (voucher.getDiscountValue() / 100.0));
            discount = voucher.getMaxDiscountVnd() != null && voucher.getMaxDiscountVnd() > 0
                    ? Math.min(rawPercent, voucher.getMaxDiscountVnd())
                    : rawPercent;
        } else {
            discount = voucher.getDiscountValue();
        }

        return ValidateVoucherResponse.builder()
                .code(voucher.getCode())
                .valid(true)
                .discountAmountVnd(discount)
                .description(voucher.getDescription())
                .build();
    }

    @Transactional
    public void consumeVoucher(String code) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        String codeUpper = code.trim().toUpperCase(Locale.ROOT);
        VoucherEntity voucher = voucherRepository.findById(codeUpper)
                .orElseThrow(() -> new AppException(ProductErrorCode.VOUCHER_INVALID));
        Instant now = Instant.now();
        if (!voucher.isActive()
                || (voucher.getStartsAt() != null && now.isBefore(voucher.getStartsAt()))
                || (voucher.getExpiresAt() != null && now.isAfter(voucher.getExpiresAt()))) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " đã hết hiệu lực.");
        }
        int updated = voucherRepository.incrementUsedCountAtomically(codeUpper);
        if (updated == 0) {
            throw new AppException(ProductErrorCode.VOUCHER_INVALID,
                    "Mã giảm giá " + codeUpper + " đã hết lượt sử dụng.");
        }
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
                Optional<ProductSkuEntity> skuOpt = resolveSkuEntity(line.getSkuId(), line.getSkuCode());
                if (skuOpt.isPresent()) {
                    ProductSkuEntity sku = skuOpt.get();
                    ProductEntity product = productRepository.findById(sku.getProductId())
                            .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
                    long unitPrice = sku.getBasePriceVnd();
                    long lineTotal = unitPrice * qty;
                    subtotal += lineTotal;
                    quotedLines.add(PricingQuoteResponse.QuotedLine.builder()
                            .skuId(sku.getId())
                            .productId(product.getId())
                            .productName(product.getName())
                            .skuCode(sku.getSkuCode())
                            .weightGrams(sku.getWeightGrams())
                            .quantity(qty)
                            .unitPriceVnd(unitPrice)
                            .subtotalVnd(lineTotal)
                            .flashSaleItemId(null)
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
        Optional<ProductSkuEntity> skuOpt = resolveSkuEntity(request.getSkuId(), request.getSkuCode());
        if (skuOpt.isPresent()) {
            ProductSkuEntity sku = skuOpt.get();
            ProductEntity product = productRepository.findById(sku.getProductId())
                    .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
            if (!product.isActive()) {
                throw new AppException(ProductErrorCode.PRODUCT_OUT_OF_STOCK,
                        "Sản phẩm \"" + product.getName() + "\" đã ngừng kinh doanh.");
            }
            int updated = productSkuRepository.decrementStockAtomically(sku.getId(), request.getQuantity());
            if (updated == 0) {
                throw new AppException(
                        ProductErrorCode.PRODUCT_OUT_OF_STOCK,
                        "Biến thể \"" + sku.getSkuCode() + "\" không đủ số lượng tồn kho."
                );
            }
            syncProductSummaryFromSkus(product);
            catalogCacheService.evictCatalogCache();
            return toProductDto(product);
        }

        ProductEntity product = resolveProductEntity(request.getSkuId(), request.getSkuCode());
        int updated = productRepository.decrementStockAtomically(product.getId(), request.getQuantity());
        if (updated == 0) {
            throw new AppException(
                    ProductErrorCode.PRODUCT_OUT_OF_STOCK,
                    "Sản phẩm \"" + product.getName() + "\" không đủ số lượng tồn kho."
            );
        }
        catalogCacheService.evictCatalogCache();
        return toProductDto(productRepository.findById(product.getId()).orElse(product));
    }

    @Transactional
    public ProductDto releaseCatalogStock(CatalogStockRequest request) {
        Optional<ProductSkuEntity> skuOpt = resolveSkuEntity(request.getSkuId(), request.getSkuCode());
        if (skuOpt.isPresent()) {
            ProductSkuEntity sku = skuOpt.get();
            ProductEntity product = productRepository.findById(sku.getProductId())
                    .orElseThrow(() -> new AppException(ProductErrorCode.PRODUCT_NOT_FOUND));
            productSkuRepository.incrementStockAtomically(sku.getId(), request.getQuantity());
            syncProductSummaryFromSkus(product);
            catalogCacheService.evictCatalogCache();
            return toProductDto(product);
        }

        ProductEntity product = resolveProductEntity(request.getSkuId(), request.getSkuCode());
        productRepository.incrementStockAtomically(product.getId(), request.getQuantity());
        catalogCacheService.evictCatalogCache();
        return toProductDto(productRepository.findById(product.getId()).orElse(product));
    }

    private Optional<ProductSkuEntity> resolveSkuEntity(String skuId, String skuCode) {
        if (StringUtils.hasText(skuId)) {
            Optional<ProductSkuEntity> byId = productSkuRepository.findById(skuId.trim());
            if (byId.isPresent()) return byId;
        }
        if (StringUtils.hasText(skuCode)) {
            Optional<ProductSkuEntity> byCode = productSkuRepository.findBySkuCode(skuCode.trim().toUpperCase(Locale.ROOT));
            if (byCode.isPresent()) return byCode;
        }
        return Optional.empty();
    }

    private void syncProductSummaryFromSkus(ProductEntity product) {
        List<ProductSkuEntity> activeSkus = productSkuRepository.findByProductIdAndActiveTrueOrderByWeightGramsAsc(product.getId());
        if (!activeSkus.isEmpty()) {
            ProductSkuEntity primary = activeSkus.get(0);
            product.setSkuCode(primary.getSkuCode());
            product.setWeightGrams(primary.getWeightGrams());
            product.setBasePriceVnd(primary.getBasePriceVnd());
            product.setAvailableStock(primary.getAvailableStock());
            productRepository.save(product);
        }
    }

    private List<ProductDto> mapProductDtosWithSkus(List<ProductEntity> products) {
        if (products.isEmpty()) return List.of();
        List<String> productIds = products.stream().map(ProductEntity::getId).toList();
        Map<String, List<ProductSkuEntity>> skusByProduct = productSkuRepository
                .findByProductIdInAndActiveTrueOrderByWeightGramsAsc(productIds)
                .stream()
                .collect(Collectors.groupingBy(ProductSkuEntity::getProductId));
        return products.stream()
                .map(p -> ProductDto.from(p, skusByProduct.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    private ProductDto toProductDto(ProductEntity product) {
        return ProductDto.from(product, productSkuRepository.findByProductIdAndActiveTrueOrderByWeightGramsAsc(product.getId()));
    }

    private FlashSaleCampaignDto toCampaignDto(
            FlashSaleCampaignEntity campaign,
            Map<String, String> thumbs,
            Instant now
    ) {
        List<FlashSaleItemEntity> items = flashSaleItemRepository.findByCampaignId(campaign.getId());
        return FlashSaleCampaignDto.builder()
                .id(campaign.getId())
                .title(campaign.getTitle())
                .bannerUrl(campaign.getBannerUrl())
                .startTime(campaign.getStartTime().toString())
                .endTime(campaign.getEndTime().toString())
                .status(campaign.getStatus())
                .serverCurrentTime(now.toString())
                .items(items.stream()
                        .map(i -> FlashSaleCampaignDto.ItemDto.from(i, thumbs.get(i.getProductId())))
                        .toList())
                .build();
    }

    private Instant parseInstantStrict(String value) {
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new AppException(ProductErrorCode.CAMPAIGN_INVALID_TIME_RANGE,
                    "Định dạng thời gian không hợp lệ (yêu cầu ISO-8601 UTC): " + value);
        }
    }

    private String normalizeCampaignStatus(String raw, String fallback) {
        if (!StringUtils.hasText(raw)) return fallback;
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "UPCOMING", "ACTIVE", "ENDED", "CANCELLED" -> upper;
            default -> fallback;
        };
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

    @Transactional
    public ProductImportResultDto importProductsCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND, "Vui lòng chọn tệp CSV để import.");
        }
        List<String> errors = new ArrayList<>();
        List<ProductDto> imported = new ArrayList<>();
        int totalRows = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            List<List<String>> records = parseCsvRecords(reader);
            boolean headerSeen = false;
            int rowNum = 0;
            for (List<String> cols : records) {
                rowNum++;
                if (cols.isEmpty() || (cols.size() == 1 && !StringUtils.hasText(cols.get(0)))) {
                    continue;
                }
                if (!headerSeen) {
                    headerSeen = true;
                    if (cols.get(0).trim().equalsIgnoreCase("name")) {
                        continue;
                    }
                }
                totalRows++;
                if (cols.size() < 6) {
                    errors.add("Dòng " + rowNum + ": Thiếu cột bắt buộc (cần tối thiểu 6 cột: name,skuCode,category,supplierName,basePriceVnd,availableStock).");
                    continue;
                }
                String name = cols.get(0).trim();
                String skuCode = cols.get(1).trim().toUpperCase(Locale.ROOT);
                String category = cols.size() > 2 && StringUtils.hasText(cols.get(2)) ? cols.get(2).trim().toUpperCase(Locale.ROOT) : "SINGLE_ORIGIN";
                String supplier = cols.size() > 3 && StringUtils.hasText(cols.get(3)) ? cols.get(3).trim() : "Đối tác RoastRush";
                String priceRaw = cols.get(4).trim();
                String stockRaw = cols.get(5).trim();
                String origin = cols.size() > 6 && StringUtils.hasText(cols.get(6)) ? cols.get(6).trim() : "Vietnam";
                String region = cols.size() > 7 && StringUtils.hasText(cols.get(7)) ? cols.get(7).trim() : "Cầu Đất";
                String varietal = cols.size() > 8 && StringUtils.hasText(cols.get(8)) ? cols.get(8).trim() : "Bourbon";
                String altitude = cols.size() > 9 && StringUtils.hasText(cols.get(9)) ? cols.get(9).trim() : "1,600m";
                String scaRaw = cols.size() > 10 ? cols.get(10).trim() : "86.5";
                String roastRaw = cols.size() > 11 && StringUtils.hasText(cols.get(11)) ? cols.get(11).trim().toUpperCase(Locale.ROOT) : "MEDIUM";
                String processRaw = cols.size() > 12 && StringUtils.hasText(cols.get(12)) ? cols.get(12).trim().toUpperCase(Locale.ROOT) : "WASHED";
                String desc = cols.size() > 13 && StringUtils.hasText(cols.get(13)) ? cols.get(13).trim() : "";
                String notes = cols.size() > 14 && StringUtils.hasText(cols.get(14)) ? cols.get(14).trim() : "";
                String thumb = cols.size() > 15 && StringUtils.hasText(cols.get(15)) ? cols.get(15).trim() : "/images/products/vietnam-caudat.jpg";

                if (!StringUtils.hasText(name) || !StringUtils.hasText(skuCode)) {
                    errors.add("Dòng " + rowNum + ": Tên sản phẩm và mã SKU không được để trống.");
                    continue;
                }
                if (productRepository.findBySkuCode(skuCode).isPresent() || productSkuRepository.findBySkuCode(skuCode).isPresent()) {
                    errors.add("Dòng " + rowNum + ": Mã SKU \"" + skuCode + "\" đã tồn tại.");
                    continue;
                }
                long basePrice;
                int stock;
                double sca;
                try {
                    basePrice = Long.parseLong(priceRaw);
                    stock = Integer.parseInt(stockRaw);
                    sca = StringUtils.hasText(scaRaw) ? Double.parseDouble(scaRaw) : 86.5;
                } catch (NumberFormatException nfe) {
                    errors.add("Dòng " + rowNum + ": Giá, tồn kho hoặc điểm SCA không đúng định dạng số.");
                    continue;
                }
                if (basePrice < 1000 || stock < 0) {
                    errors.add("Dòng " + rowNum + ": Giá phải >= 1000 và tồn kho >= 0.");
                    continue;
                }

                RoastLevel roastLevel;
                try {
                    roastLevel = RoastLevel.valueOf(roastRaw);
                } catch (IllegalArgumentException ex) {
                    errors.add("Dòng " + rowNum + ": Giá trị roastLevel \"" + roastRaw + "\" không hợp lệ (hợp lệ: " + Arrays.toString(RoastLevel.values()) + ").");
                    continue;
                }
                ProcessMethod processMethod;
                try {
                    processMethod = ProcessMethod.valueOf(processRaw);
                } catch (IllegalArgumentException ex) {
                    errors.add("Dòng " + rowNum + ": Giá trị processMethod \"" + processRaw + "\" không hợp lệ (hợp lệ: " + Arrays.toString(ProcessMethod.values()) + ").");
                    continue;
                }

                CreateProductRequest req = CreateProductRequest.builder()
                        .name(name)
                        .skuCode(skuCode)
                        .category(category)
                        .supplierName(supplier)
                        .basePriceVnd(basePrice)
                        .availableStock(stock)
                        .originCountry(origin)
                        .region(region)
                        .varietal(varietal)
                        .altitudeMasl(altitude)
                        .cuppingScore(sca)
                        .roastLevel(roastLevel)
                        .processMethod(processMethod)
                        .shortDescription(desc)
                        .tastingNotes(StringUtils.hasText(notes)
                                ? Arrays.stream(notes.split("\\|")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                                : List.of("Caramel", "Sweet Citrus"))
                        .thumbnailUrl(thumb)
                        .build();

                imported.add(createProduct(req));
            }
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể đọc tệp CSV import sản phẩm: " + ex.getMessage(), ex);
        }

        return ProductImportResultDto.builder()
                .totalRows(totalRows)
                .importedCount(imported.size())
                .skippedCount(totalRows - imported.size())
                .errors(errors)
                .importedProducts(imported)
                .build();
    }

    private static final String PRODUCT_CSV_HEADER =
            "name,skuCode,category,supplierName,basePriceVnd,availableStock,originCountry,region,varietal,altitudeMasl,cuppingScore,roastLevel,processMethod,shortDescription,tastingNotes,thumbnailUrl";

    @Transactional(readOnly = true)
    public String exportProductsCsv(String keyword, Boolean active) {
        List<ProductEntity> items = productRepository.findAll(Sort.by(Sort.Direction.DESC, "updatedAt"));
        String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(PRODUCT_CSV_HEADER).append('\n');
        for (ProductEntity p : items) {
            if (active != null && p.isActive() != active) continue;
            if (!kw.isEmpty()) {
                boolean matches = p.getName().toLowerCase(Locale.ROOT).contains(kw)
                        || p.getSkuCode().toLowerCase(Locale.ROOT).contains(kw)
                        || (p.getSupplierName() != null && p.getSupplierName().toLowerCase(Locale.ROOT).contains(kw));
                if (!matches) continue;
            }
            String tastingNotesPipe = StringUtils.hasText(p.getTastingNotesCsv())
                    ? Arrays.stream(p.getTastingNotesCsv().split(","))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .collect(java.util.stream.Collectors.joining("|"))
                    : "";
            sb.append(csvCell(p.getName())).append(',')
                    .append(csvCell(p.getSkuCode())).append(',')
                    .append(csvCell(p.getCategory())).append(',')
                    .append(csvCell(p.getSupplierName())).append(',')
                    .append(p.getBasePriceVnd()).append(',')
                    .append(p.getAvailableStock()).append(',')
                    .append(csvCell(p.getOriginCountry())).append(',')
                    .append(csvCell(p.getRegion())).append(',')
                    .append(csvCell(p.getVarietal())).append(',')
                    .append(csvCell(p.getAltitudeMasl())).append(',')
                    .append(p.getCuppingScore()).append(',')
                    .append(csvCell(p.getRoastLevel().name())).append(',')
                    .append(csvCell(p.getProcessMethod().name())).append(',')
                    .append(csvCell(p.getShortDescription())).append(',')
                    .append(csvCell(tastingNotesPipe)).append(',')
                    .append(csvCell(p.getThumbnailUrl())).append('\n');
        }
        return sb.toString();
    }

    public String generateImportTemplateCsv() {
        return "\uFEFF"
                + PRODUCT_CSV_HEADER + "\n"
                + "\"Costa Rica Tarrazu Honey\",CRI-TARRAZU-250G,SINGLE_ORIGIN,\"Finca La Minita\",540000,30,Costa Rica,Tarrazu,Catuai,\"1,750m\",88.2,MEDIUM_LIGHT,HONEY,\"Vị ngọt mật ong vàng, đào chín và hạt dẻ cười.\",\"Mật ong vàng|Đào chín|Hạt dẻ\",/images/products/colombia-bourbon.jpg\n"
                + "\"Ấm Rót Cổ Ngỗng Fellow Stagg\",EQP-KETTLE-600,EQUIPMENT,\"Partner Gear VN\",2450000,15,USA,San Francisco,Stainless Steel,N/A,85.0,MEDIUM,WASHED,\"Ấm rót Pour Over kiểm soát dòng chảy chính xác cho Barista.\",\"Dụng cụ|Pour Over\",/images/products/vietnam-caudat.jpg\n";
    }

    /**
     * Parses RFC-4180 CSV records, preserving newlines inside quoted fields.
     */
    private List<List<String>> parseCsvRecords(BufferedReader reader) throws java.io.IOException {
        List<List<String>> records = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder currentCell = new StringBuilder();
        boolean inQuotes = false;
        boolean firstChar = true;
        int ch;
        while ((ch = reader.read()) != -1) {
            char c = (char) ch;
            if (firstChar) {
                firstChar = false;
                if (c == '\uFEFF') {
                    continue;
                }
            }
            if (c == '"') {
                if (inQuotes) {
                    reader.mark(1);
                    int next = reader.read();
                    if (next == '"') {
                        currentCell.append('"');
                    } else {
                        inQuotes = false;
                        if (next != -1) {
                            reader.reset();
                        }
                    }
                } else {
                    inQuotes = true;
                }
            } else if (c == ',' && !inQuotes) {
                currentRow.add(currentCell.toString());
                currentCell.setLength(0);
            } else if ((c == '\r' || c == '\n') && !inQuotes) {
                if (c == '\r') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next != '\n' && next != -1) {
                        reader.reset();
                    }
                }
                currentRow.add(currentCell.toString());
                currentCell.setLength(0);
                records.add(currentRow);
                currentRow = new ArrayList<>();
            } else {
                currentCell.append(c);
            }
        }
        if (currentCell.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(currentCell.toString());
            records.add(currentRow);
        }
        return records;
    }

    private String csvCell(String raw) {
        String safe = raw == null ? "" : raw.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }
}

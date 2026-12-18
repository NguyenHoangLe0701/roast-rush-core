package com.roastrush.product.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import com.roastrush.product.application.dto.*;
import com.roastrush.product.application.service.ProductFlashSaleService;
import com.roastrush.product.application.service.ProductImageStorageService;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import com.roastrush.product.infrastructure.client.AdminAuditClient;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProductCatalogController {

    private final ProductFlashSaleService service;
    private final ProductImageStorageService imageStorageService;
    private final AdminAuditClient adminAuditClient;

    @GetMapping("/products")
    public ResponseEntity<ApiResponse<List<ProductDto>>> listProducts() {
        return ResponseEntity.ok(ApiResponse.ok(service.listProducts()));
    }

    @GetMapping("/products/{slug}")
    public ResponseEntity<ApiResponse<ProductDto>> getBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(service.getProductBySlug(slug)));
    }

    @GetMapping("/admin/products")
    public ResponseEntity<ApiResponse<PageResponse<ProductDto>>> listAdminProductsPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean lowStockOnly,
            @RequestParam(defaultValue = "UPDATED_DESC") String sort
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                service.listAdminProductsPage(page, size, keyword, active, lowStockOnly, sort)
        ));
    }

    @PostMapping(value = "/admin/products/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProductImageStorageService.StoredImageResult>> uploadProductImage(
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã tải lên ảnh sản phẩm.",
                imageStorageService.storeImage(file)
        ));
    }

    @GetMapping(value = "/admin/products/export", produces = "text/csv; charset=UTF-8")
    public ResponseEntity<byte[]> exportProductsCsv(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean active
    ) {
        byte[] csv = service.exportProductsCsv(keyword, active).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"roastrush-products.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping(value = "/admin/products/import-template", produces = "text/csv; charset=UTF-8")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        byte[] csv = service.generateImportTemplateCsv().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"roastrush-products-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @PostMapping(value = "/admin/products/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProductImportResultDto>> importProductsCsv(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestParam("file") MultipartFile file
    ) {
        ProductImportResultDto result = service.importProductsCsv(file);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "PRODUCT_BULK_IMPORTED",
                "PRODUCT",
                "bulk-csv",
                "Import CSV sản phẩm từ đối tác: " + result.getImportedCount() + "/" + result.getTotalRows() + " dòng thành công",
                null,
                "imported=" + result.getImportedCount() + ",skipped=" + result.getSkippedCount()
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã import " + result.getImportedCount() + "/" + result.getTotalRows() + " sản phẩm.",
                result
        ));
    }

    @GetMapping("/products/images/{filename:.+}")
    public ResponseEntity<Resource> getProductImage(@PathVariable String filename) {
        ProductImageStorageService.LoadedImageResult loaded = imageStorageService.loadImage(filename);
        return ResponseEntity.ok()
                .contentType(loaded.mediaType())
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .body(loaded.resource());
    }

    @PostMapping("/admin/products")
    public ResponseEntity<ApiResponse<ProductDto>> createProduct(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateProductRequest request
    ) {
        ProductDto created = service.createProduct(request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "PRODUCT_CREATED",
                "PRODUCT",
                created.getId(),
                "Tạo sản phẩm mới: " + created.getName(),
                null,
                "price=" + request.getBasePriceVnd() + ",stock=" + request.getAvailableStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo sản phẩm mới.", created));
    }

    @PutMapping("/admin/products/{productId}")
    public ResponseEntity<ApiResponse<ProductDto>> updateProduct(
            @PathVariable String productId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody UpdateProductRequest request
    ) {
        ProductDto updated = service.updateProduct(productId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "PRODUCT_UPDATED",
                "PRODUCT",
                productId,
                "Cập nhật sản phẩm " + updated.getName(),
                null,
                "price=" + request.getBasePriceVnd() + ",stock=" + request.getAvailableStock() + ",active=" + updated.isActive()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật sản phẩm.", updated));
    }

    @DeleteMapping("/admin/products/{productId}")
    public ResponseEntity<ApiResponse<ProductDto>> discontinueProduct(
            @PathVariable String productId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        ProductDto discontinued = service.discontinueProduct(productId);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "PRODUCT_DISCONTINUED",
                "PRODUCT",
                productId,
                "Ngừng kinh doanh sản phẩm " + discontinued.getName(),
                "active=true",
                "active=false"
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã ngừng kinh doanh sản phẩm.", discontinued));
    }

    @PostMapping("/admin/products/{productId}/skus")
    public ResponseEntity<ApiResponse<ProductDto>> addProductSku(
            @PathVariable String productId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateProductSkuRequest request
    ) {
        ProductDto updated = service.addProductSku(productId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "SKU_CREATED",
                "PRODUCT",
                productId,
                "Thêm biến thể SKU " + request.getSkuCode() + " (" + request.getWeightGrams() + "g)",
                null,
                "price=" + request.getBasePriceVnd() + ",stock=" + request.getAvailableStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã thêm biến thể SKU mới.", updated));
    }

    @PutMapping("/admin/products/{productId}/skus/{skuId}")
    public ResponseEntity<ApiResponse<ProductDto>> updateProductSku(
            @PathVariable String productId,
            @PathVariable String skuId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody UpdateProductSkuRequest request
    ) {
        ProductDto updated = service.updateProductSku(productId, skuId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "SKU_UPDATED",
                "PRODUCT",
                skuId,
                "Cập nhật biến thể SKU " + skuId + " của sản phẩm " + productId,
                null,
                "price=" + request.getBasePriceVnd() + ",stock=" + request.getAvailableStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật biến thể SKU.", updated));
    }

    @DeleteMapping("/admin/products/{productId}/skus/{skuId}")
    public ResponseEntity<ApiResponse<ProductDto>> deleteProductSku(
            @PathVariable String productId,
            @PathVariable String skuId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        ProductDto updated = service.deleteProductSku(productId, skuId);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "SKU_DELETED",
                "PRODUCT",
                skuId,
                "Xóa biến thể SKU " + skuId + " khỏi sản phẩm " + productId,
                null,
                "deleted=true"
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa biến thể SKU.", updated));
    }

    @PatchMapping("/admin/skus/{productId}/stock")
    public ResponseEntity<ApiResponse<ProductDto>> updateStock(
            @PathVariable String productId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody UpdateStockRequest request
    ) {
        ProductDto updated = service.updateProductStock(productId, request.getAvailableStock());
        adminAuditClient.record(
                actorId,
                actorEmail,
                "STOCK_UPDATED",
                "PRODUCT",
                productId,
                "Cập nhật tồn kho sản phẩm " + updated.getName() + " = " + request.getAvailableStock(),
                null,
                "availableStock=" + request.getAvailableStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật tồn kho SKU.", updated));
    }

    @GetMapping("/flash-sales/items")
    public ResponseEntity<ApiResponse<List<FlashSaleItemEntity>>> listFlashSaleItems() {
        return ResponseEntity.ok(ApiResponse.ok(service.listFlashSaleItems()));
    }

    @GetMapping("/flash-sales/active")
    public ResponseEntity<ApiResponse<FlashSaleCampaignDto>> getActiveCampaign() {
        return ResponseEntity.ok(ApiResponse.ok(service.getActiveCampaign()));
    }

    @GetMapping("/admin/flash-sales/campaigns")
    public ResponseEntity<ApiResponse<List<FlashSaleCampaignDto>>> listAllCampaigns() {
        return ResponseEntity.ok(ApiResponse.ok(service.listAllCampaigns()));
    }

    @PostMapping("/admin/flash-sales/campaigns")
    public ResponseEntity<ApiResponse<FlashSaleCampaignDto>> createCampaign(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateFlashSaleCampaignRequest request
    ) {
        FlashSaleCampaignDto created = service.createCampaign(request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "FLASH_SALE_CAMPAIGN_CREATED",
                "FLASH_SALE",
                created.getId(),
                "Tạo chiến dịch Flash Sale: " + created.getTitle(),
                null,
                "status=" + created.getStatus()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo chiến dịch Flash Sale mới.", created));
    }

    @PutMapping("/admin/flash-sales/campaigns/{campaignId}")
    public ResponseEntity<ApiResponse<FlashSaleCampaignDto>> updateCampaign(
            @PathVariable String campaignId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody UpdateFlashSaleCampaignRequest request
    ) {
        FlashSaleCampaignDto updated = service.updateCampaign(campaignId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "FLASH_SALE_CAMPAIGN_UPDATED",
                "FLASH_SALE",
                campaignId,
                "Cập nhật chiến dịch Flash Sale " + updated.getTitle(),
                null,
                "status=" + updated.getStatus()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật chiến dịch Flash Sale.", updated));
    }

    @PostMapping("/admin/flash-sales/{campaignId}/items")
    public ResponseEntity<ApiResponse<FlashSaleItemEntity>> addFlashSaleItem(
            @PathVariable String campaignId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateFlashSaleItemRequest request
    ) {
        FlashSaleItemEntity item = service.addFlashSaleItem(campaignId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "FLASH_SALE_ITEM_CREATED",
                "FLASH_SALE",
                item.getId(),
                "Thêm suất Flash Sale " + item.getProductName(),
                null,
                "salePrice=" + item.getSalePriceVnd() + ",stock=" + item.getTotalAllocatedStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã thêm suất Flash Sale.", item));
    }

    @PatchMapping("/admin/flash-sales/items/{itemId}")
    public ResponseEntity<ApiResponse<FlashSaleItemEntity>> updateFlashSaleItem(
            @PathVariable String itemId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @RequestBody UpdateFlashSaleItemRequest request
    ) {
        FlashSaleItemEntity item = service.updateFlashSaleItem(itemId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "FLASH_SALE_ITEM_UPDATED",
                "FLASH_SALE",
                itemId,
                "Cập nhật suất Flash Sale " + item.getProductName(),
                null,
                "salePrice=" + item.getSalePriceVnd() + ",remaining=" + item.getRemainingStock()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật suất Flash Sale.", item));
    }

    @DeleteMapping("/admin/flash-sales/items/{itemId}")
    public ResponseEntity<ApiResponse<Void>> deleteFlashSaleItem(
            @PathVariable String itemId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        service.deleteFlashSaleItem(itemId);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "FLASH_SALE_ITEM_DELETED",
                "FLASH_SALE",
                itemId,
                "Gỡ suất Flash Sale " + itemId,
                null,
                "deleted=true"
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã gỡ suất khỏi chiến dịch Flash Sale.", null));
    }

    @PostMapping("/flash-sales/reserve")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> reserveFlashSale(
            @RequestHeader(value = "X-User-Id", required = false) String authenticatedUserId,
            @RequestHeader(value = "X-User-Role", required = false) String authenticatedRole,
            @Valid @RequestBody ReserveFlashSaleRequest request
    ) {
        if (authenticatedUserId != null && !authenticatedUserId.isBlank() && !"ADMIN".equalsIgnoreCase(authenticatedRole)) {
            request.setUserId(authenticatedUserId);
        }
        return ResponseEntity.ok(ApiResponse.ok("Giữ suất Flash Sale thành công.", service.reserveFlashSaleStock(request)));
    }

    @PostMapping("/flash-sales/release")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> releaseFlashSale(
            @RequestHeader(value = "X-User-Id", required = false) String authenticatedUserId,
            @RequestHeader(value = "X-User-Role", required = false) String authenticatedRole,
            @Valid @RequestBody ReleaseFlashSaleRequest request
    ) {
        if (authenticatedUserId != null && !authenticatedUserId.isBlank() && !"ADMIN".equalsIgnoreCase(authenticatedRole)) {
            request.setUserId(authenticatedUserId);
        }
        return ResponseEntity.ok(ApiResponse.ok("Đã hoàn trả tồn kho Flash Sale.", service.releaseFlashSaleStock(request)));
    }

    @PostMapping("/internal/flash-sales/reserve")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> reserveFlashSaleInternal(
            @Valid @RequestBody ReserveFlashSaleRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Giữ suất Flash Sale thành công.", service.reserveFlashSaleStock(request)));
    }

    @PostMapping("/internal/flash-sales/release")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> releaseFlashSaleInternal(
            @Valid @RequestBody ReleaseFlashSaleRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã hoàn trả tồn kho Flash Sale.", service.releaseFlashSaleStock(request)));
    }

    @PostMapping("/admin/flash-sales/{campaignId}/warmup-redis")
    public ResponseEntity<ApiResponse<Map<String, Object>>> warmupRedis(@PathVariable String campaignId) {
        int warmed = service.warmupRedisCampaign(campaignId);
        return ResponseEntity.ok(ApiResponse.ok("Đã đồng bộ tồn kho Flash Sale lên Redis.", Map.of(
                "campaignId", campaignId,
                "warmedItems", warmed
        )));
    }

    @GetMapping("/vouchers")
    public ResponseEntity<ApiResponse<List<VoucherEntity>>> listVouchers() {
        return ResponseEntity.ok(ApiResponse.ok(service.listVouchers()));
    }

    @GetMapping("/admin/vouchers")
    public ResponseEntity<ApiResponse<List<VoucherEntity>>> listAllVouchersAdmin() {
        return ResponseEntity.ok(ApiResponse.ok(service.listAllVouchersAdmin()));
    }

    @PostMapping("/admin/vouchers")
    public ResponseEntity<ApiResponse<VoucherEntity>> createVoucher(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateVoucherRequest request
    ) {
        VoucherEntity created = service.createVoucher(request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "VOUCHER_CREATED",
                "VOUCHER",
                created.getCode(),
                "Phát hành Voucher " + created.getCode(),
                null,
                "type=" + created.getDiscountType() + ",value=" + created.getDiscountValue()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo mã giảm giá mới.", created));
    }

    @PutMapping("/admin/vouchers/{code}")
    public ResponseEntity<ApiResponse<VoucherEntity>> updateVoucher(
            @PathVariable String code,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody UpdateVoucherRequest request
    ) {
        VoucherEntity updated = service.updateVoucher(code, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "VOUCHER_UPDATED",
                "VOUCHER",
                updated.getCode(),
                "Cập nhật Voucher " + updated.getCode(),
                null,
                "active=" + updated.isActive() + ",limit=" + updated.getUsageLimit()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật mã giảm giá.", updated));
    }

    @DeleteMapping("/admin/vouchers/{code}")
    public ResponseEntity<ApiResponse<Void>> deleteVoucher(
            @PathVariable String code,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        service.deleteVoucher(code);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "VOUCHER_DELETED",
                "VOUCHER",
                code.trim().toUpperCase(),
                "Xóa Voucher " + code.trim().toUpperCase(),
                null,
                "deleted=true"
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa mã giảm giá.", null));
    }

    @PostMapping("/vouchers/validate")
    public ResponseEntity<ApiResponse<ValidateVoucherResponse>> validateVoucher(
            @Valid @RequestBody ValidateVoucherRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(service.validateVoucher(request)));
    }

    @PostMapping("/internal/vouchers/{code}/consume")
    public ResponseEntity<ApiResponse<Void>> consumeVoucher(@PathVariable String code) {
        service.consumeVoucher(code);
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận lượt sử dụng Voucher.", null));
    }

    @PostMapping("/internal/pricing/quote")
    public ResponseEntity<ApiResponse<PricingQuoteResponse>> quotePricing(
            @Valid @RequestBody PricingQuoteRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(service.quoteOrderPricing(request)));
    }

    @PostMapping("/internal/catalog/reserve")
    public ResponseEntity<ApiResponse<ProductDto>> reserveCatalogStock(
            @Valid @RequestBody CatalogStockRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã trừ tồn kho sản phẩm.", service.reserveCatalogStock(request)));
    }

    @PostMapping("/internal/catalog/release")
    public ResponseEntity<ApiResponse<ProductDto>> releaseCatalogStock(
            @Valid @RequestBody CatalogStockRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã hoàn tồn kho sản phẩm.", service.releaseCatalogStock(request)));
    }
}

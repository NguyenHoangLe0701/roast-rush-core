package com.roastrush.product.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.product.application.dto.*;
import com.roastrush.product.application.service.ProductFlashSaleService;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProductCatalogController {

    private final ProductFlashSaleService service;

    @GetMapping("/products")
    public ResponseEntity<ApiResponse<List<ProductDto>>> listProducts() {
        return ResponseEntity.ok(ApiResponse.ok(service.listProducts()));
    }

    @GetMapping("/products/{slug}")
    public ResponseEntity<ApiResponse<ProductDto>> getBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(service.getProductBySlug(slug)));
    }

    @PostMapping("/admin/products")
    public ResponseEntity<ApiResponse<ProductDto>> createProduct(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo sản phẩm mới.", service.createProduct(request)));
    }

    @PutMapping("/admin/products/{productId}")
    public ResponseEntity<ApiResponse<ProductDto>> updateProduct(
            @PathVariable String productId,
            @RequestBody UpdateProductRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật sản phẩm.", service.updateProduct(productId, request)));
    }

    @PatchMapping("/admin/skus/{productId}/stock")
    public ResponseEntity<ApiResponse<ProductDto>> updateStock(
            @PathVariable String productId,
            @Valid @RequestBody UpdateStockRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật tồn kho SKU.",
                service.updateProductStock(productId, request.getAvailableStock())
        ));
    }

    @GetMapping("/flash-sales/items")
    public ResponseEntity<ApiResponse<List<FlashSaleItemEntity>>> listFlashSaleItems() {
        return ResponseEntity.ok(ApiResponse.ok(service.listFlashSaleItems()));
    }

    @GetMapping("/flash-sales/active")
    public ResponseEntity<ApiResponse<FlashSaleCampaignDto>> getActiveCampaign() {
        return ResponseEntity.ok(ApiResponse.ok(service.getActiveCampaign()));
    }

    @PostMapping("/admin/flash-sales/{campaignId}/items")
    public ResponseEntity<ApiResponse<FlashSaleItemEntity>> addFlashSaleItem(
            @PathVariable String campaignId,
            @Valid @RequestBody CreateFlashSaleItemRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã thêm suất Flash Sale.", service.addFlashSaleItem(campaignId, request)));
    }

    @PatchMapping("/admin/flash-sales/items/{itemId}")
    public ResponseEntity<ApiResponse<FlashSaleItemEntity>> updateFlashSaleItem(
            @PathVariable String itemId,
            @RequestBody UpdateFlashSaleItemRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật suất Flash Sale.", service.updateFlashSaleItem(itemId, request)));
    }

    @PostMapping("/flash-sales/reserve")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> reserveFlashSale(
            @Valid @RequestBody ReserveFlashSaleRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Giữ suất Flash Sale thành công.", service.reserveFlashSaleStock(request)));
    }

    @PostMapping("/flash-sales/release")
    public ResponseEntity<ApiResponse<FlashSaleActionResponse>> releaseFlashSale(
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

    @PostMapping("/admin/vouchers")
    public ResponseEntity<ApiResponse<VoucherEntity>> createVoucher(@Valid @RequestBody CreateVoucherRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo mã giảm giá mới.", service.createVoucher(request)));
    }

    @DeleteMapping("/admin/vouchers/{code}")
    public ResponseEntity<ApiResponse<Void>> deleteVoucher(@PathVariable String code) {
        service.deleteVoucher(code);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa mã giảm giá.", null));
    }

    @PostMapping("/vouchers/validate")
    public ResponseEntity<ApiResponse<ValidateVoucherResponse>> validateVoucher(
            @Valid @RequestBody ValidateVoucherRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(service.validateVoucher(request)));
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

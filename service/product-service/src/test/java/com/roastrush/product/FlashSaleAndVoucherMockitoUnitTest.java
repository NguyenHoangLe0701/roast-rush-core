package com.roastrush.product;

import com.roastrush.common.exception.AppException;
import com.roastrush.product.application.dto.FlashSaleActionResponse;
import com.roastrush.product.application.dto.ReserveFlashSaleRequest;
import com.roastrush.product.application.dto.ValidateVoucherRequest;
import com.roastrush.product.application.dto.ValidateVoucherResponse;
import com.roastrush.product.application.service.ProductFlashSaleService;
import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import com.roastrush.product.domain.entity.VoucherEntity;
import com.roastrush.product.domain.model.ProductErrorCode;
import com.roastrush.product.domain.model.VoucherDiscountType;
import com.roastrush.product.domain.repository.FlashSaleCampaignRepository;
import com.roastrush.product.domain.repository.FlashSaleItemRepository;
import com.roastrush.product.domain.repository.ProductRepository;
import com.roastrush.product.domain.repository.ProductSkuRepository;
import com.roastrush.product.domain.repository.VoucherRepository;
import com.roastrush.product.infrastructure.cache.ProductCatalogCacheService;
import com.roastrush.product.infrastructure.engine.FlashSaleLuaEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlashSaleAndVoucherMockitoUnitTest {

    @Mock private ProductRepository productRepository;
    @Mock private ProductSkuRepository productSkuRepository;
    @Mock private FlashSaleCampaignRepository flashSaleCampaignRepository;
    @Mock private FlashSaleItemRepository flashSaleItemRepository;
    @Mock private VoucherRepository voucherRepository;
    @Mock private FlashSaleLuaEngine luaEngine;
    @Mock private ProductCatalogCacheService catalogCacheService;

    @InjectMocks
    private ProductFlashSaleService service;

    private FlashSaleItemEntity sampleFsItem(int maxPerCustomer) {
        return FlashSaleItemEntity.builder()
                .id("fs-01")
                .maxPerCustomer(maxPerCustomer)
                .soldQuantity(0)
                .build();
    }

    @Test
    @DisplayName("[FLASH-002] Reserve exact remaining stock (qty=10) succeeds with remainingStock=0")
    void reserveExactStock_succeedsWithZeroRemaining() {
        FlashSaleItemEntity item = sampleFsItem(10);
        when(flashSaleItemRepository.findById("fs-01")).thenReturn(Optional.of(item));
        when(luaEngine.reserveStockAtomically("fs-01", "usr-1", 10, 10)).thenReturn(0L);
        when(flashSaleItemRepository.decrementStockAtomically("fs-01", 10)).thenReturn(1);
        when(luaEngine.getRemainingStock("fs-01")).thenReturn(0);

        FlashSaleActionResponse resp = service.reserveFlashSaleStock(
                ReserveFlashSaleRequest.builder().flashSaleItemId("fs-01").userId("usr-1").quantity(10).build()
        );

        assertThat(resp.getRemainingStock()).isZero();
        assertThat(resp.getStatus()).isEqualTo("RESERVED");
    }

    @Test
    @DisplayName("[FLASH-003] Reserve over stock (qty=11 when stock=10) throws FLASH_SALE_SOLD_OUT")
    void reserveOverStock_throwsSoldOutAndDoesNotDecrementDb() {
        FlashSaleItemEntity item = sampleFsItem(20);
        when(flashSaleItemRepository.findById("fs-01")).thenReturn(Optional.of(item));
        when(luaEngine.reserveStockAtomically("fs-01", "usr-1", 11, 20)).thenReturn(-1L);

        assertThatThrownBy(() -> service.reserveFlashSaleStock(
                ReserveFlashSaleRequest.builder().flashSaleItemId("fs-01").userId("usr-1").quantity(11).build()
        ))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ProductErrorCode.FLASH_SALE_SOLD_OUT));

        verify(flashSaleItemRepository, never()).decrementStockAtomically("fs-01", 11);
    }

    @Test
    @DisplayName("[FLASH-007] Reserve when remaining stock is 0 throws FLASH_SALE_SOLD_OUT")
    void reserveWhenSoldOut_throwsSoldOut() {
        FlashSaleItemEntity item = sampleFsItem(5);
        when(flashSaleItemRepository.findById("fs-01")).thenReturn(Optional.of(item));
        when(luaEngine.reserveStockAtomically("fs-01", "usr-1", 1, 5)).thenReturn(-1L);

        assertThatThrownBy(() -> service.reserveFlashSaleStock(
                ReserveFlashSaleRequest.builder().flashSaleItemId("fs-01").userId("usr-1").quantity(1).build()
        ))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ProductErrorCode.FLASH_SALE_SOLD_OUT));
    }

    @Test
    @DisplayName("[ORD-006] Percent voucher (20%, maxDiscount=100,000) caps at 100,000 on 1M order and calculates 40,000 on 200k order")
    void validatePercentVoucher_capsAtMaxDiscount() {
        VoucherEntity voucher = VoucherEntity.builder()
                .code("VIP20")
                .active(true)
                .discountType(VoucherDiscountType.PERCENT)
                .discountValue(20L)
                .maxDiscountVnd(100_000L)
                .minOrderVnd(100_000L)
                .startsAt(Instant.now().minus(1, ChronoUnit.DAYS))
                .expiresAt(Instant.now().plus(1, ChronoUnit.DAYS))
                .usageLimit(100)
                .usedCount(0)
                .build();
        when(voucherRepository.findById("VIP20")).thenReturn(Optional.of(voucher));

        ValidateVoucherResponse capped = service.validateVoucher(new ValidateVoucherRequest("VIP20", 1_000_000L));
        ValidateVoucherResponse uncapped = service.validateVoucher(new ValidateVoucherRequest("VIP20", 200_000L));

        assertThat(capped.getDiscountAmountVnd()).isEqualTo(100_000L);
        assertThat(uncapped.getDiscountAmountVnd()).isEqualTo(40_000L);
    }

    @Test
    @DisplayName("[ORD-012] Percent voucher (15%) on odd subtotal 135,000 VND computes exact rounded 20,250 VND")
    void validatePercentVoucher_roundsOddAmountConsistently() {
        VoucherEntity voucher = VoucherEntity.builder()
                .code("ODD15")
                .active(true)
                .discountType(VoucherDiscountType.PERCENT)
                .discountValue(15L)
                .maxDiscountVnd(500_000L)
                .minOrderVnd(50_000L)
                .build();
        when(voucherRepository.findById("ODD15")).thenReturn(Optional.of(voucher));

        ValidateVoucherResponse resp = service.validateVoucher(new ValidateVoucherRequest("ODD15", 135_000L));

        assertThat(resp.getDiscountAmountVnd()).isEqualTo(20_250L);
    }

    @Test
    @DisplayName("[FLASH-011] Reserve before campaign startTime must be rejected")
    void reserveBeforeCampaignStart_mustReject() {
        FlashSaleItemEntity item = sampleFsItem(5);
        item.setCampaignId("camp-future");
        when(flashSaleItemRepository.findById("fs-01")).thenReturn(Optional.of(item));
        when(luaEngine.reserveStockAtomically("fs-01", "usr-1", 1, 5)).thenReturn(9L);
        when(flashSaleItemRepository.decrementStockAtomically("fs-01", 1)).thenReturn(1);
        when(luaEngine.getRemainingStock("fs-01")).thenReturn(9);

        assertThatThrownBy(() -> service.reserveFlashSaleStock(
                ReserveFlashSaleRequest.builder().flashSaleItemId("fs-01").userId("usr-1").quantity(1).build()
        )).isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("[FLASH-012] Reserve after campaign endTime must be rejected")
    void reserveAfterCampaignEnded_mustReject() {
        FlashSaleItemEntity item = sampleFsItem(5);
        item.setCampaignId("camp-ended");
        when(flashSaleItemRepository.findById("fs-01")).thenReturn(Optional.of(item));
        when(luaEngine.reserveStockAtomically("fs-01", "usr-1", 1, 5)).thenReturn(9L);
        when(flashSaleItemRepository.decrementStockAtomically("fs-01", 1)).thenReturn(1);
        when(luaEngine.getRemainingStock("fs-01")).thenReturn(9);

        assertThatThrownBy(() -> service.reserveFlashSaleStock(
                ReserveFlashSaleRequest.builder().flashSaleItemId("fs-01").userId("usr-1").quantity(1).build()
        )).isInstanceOf(AppException.class);
    }
}

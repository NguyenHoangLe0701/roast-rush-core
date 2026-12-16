package com.roastrush.order.application.service;

import com.roastrush.order.application.dto.CartItemDto;
import com.roastrush.order.domain.entity.UserCartItemEntity;
import com.roastrush.order.domain.repository.UserCartItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserCartService {

    private final UserCartItemRepository cartItemRepository;

    @Transactional(readOnly = true)
    public List<CartItemDto> getCart(String userId) {
        if (!StringUtils.hasText(userId)) {
            return List.of();
        }
        return cartItemRepository.findByUserIdOrderByCreatedAtAsc(userId.trim())
                .stream()
                .map(CartItemDto::from)
                .toList();
    }

    @Transactional
    public List<CartItemDto> syncCart(String userId, List<CartItemDto> items) {
        if (!StringUtils.hasText(userId)) {
            return List.of();
        }
        String normalizedUserId = userId.trim();
        cartItemRepository.deleteByUserId(normalizedUserId);
        cartItemRepository.flush();

        if (items == null || items.isEmpty()) {
            return List.of();
        }

        List<UserCartItemEntity> entities = items.stream()
                .filter(i -> i != null && StringUtils.hasText(i.getSkuId()) && i.getQuantity() > 0)
                .map(i -> UserCartItemEntity.builder()
                        .id("ci-" + UUID.randomUUID().toString().substring(0, 8))
                        .userId(normalizedUserId)
                        .skuId(i.getSkuId().trim())
                        .productId(StringUtils.hasText(i.getProductId()) ? i.getProductId().trim() : i.getSkuId().trim())
                        .productName(StringUtils.hasText(i.getProductName()) ? i.getProductName().trim() : "RoastRush Coffee")
                        .skuCode(StringUtils.hasText(i.getSkuCode()) ? i.getSkuCode().trim() : i.getSkuId().trim())
                        .thumbnailUrl(i.getThumbnailUrl())
                        .weightGrams(i.getWeightGrams() > 0 ? i.getWeightGrams() : 250)
                        .grindOption(StringUtils.hasText(i.getGrindOption()) ? i.getGrindOption() : "WHOLE_BEAN")
                        .quantity(Math.max(1, i.getQuantity()))
                        .unitPriceVnd(Math.max(0L, i.getUnitPriceVnd()))
                        .flashSaleApplied(i.isFlashSaleApplied())
                        .flashSaleItemId(i.getFlashSaleItemId())
                        .maxAllowedQuantity(Math.max(1, i.getMaxAllowedQuantity()))
                        .build())
                .toList();

        return cartItemRepository.saveAll(entities).stream()
                .map(CartItemDto::from)
                .toList();
    }

    @Transactional
    public void clearCart(String userId) {
        if (StringUtils.hasText(userId)) {
            cartItemRepository.deleteByUserId(userId.trim());
        }
    }
}


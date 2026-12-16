package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.service.WishlistApplicationService;
import com.roastrush.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistApplicationService wishlistApplicationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<String>>> getWishlist(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(
                wishlistApplicationService.getWishlistProductIds(authentication.getName())
        ));
    }

    @PostMapping("/{productId}")
    public ResponseEntity<ApiResponse<List<String>>> addWishlist(
            Authentication authentication,
            @PathVariable String productId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu sản phẩm vào danh sách Yêu thích.",
                wishlistApplicationService.addToWishlist(authentication.getName(), productId)
        ));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<List<String>>> removeWishlist(
            Authentication authentication,
            @PathVariable String productId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã bỏ sản phẩm khỏi danh sách Yêu thích.",
                wishlistApplicationService.removeFromWishlist(authentication.getName(), productId)
        ));
    }
}


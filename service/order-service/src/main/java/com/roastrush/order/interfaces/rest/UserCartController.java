package com.roastrush.order.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.order.application.dto.CartItemDto;
import com.roastrush.order.application.dto.SyncCartRequest;
import com.roastrush.order.application.service.UserCartService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class UserCartController {

    private final UserCartService userCartService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CartItemDto>>> getCart(
            @RequestHeader(value = "X-User-Id", required = false) String userId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(userCartService.getCart(userId)));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<List<CartItemDto>>> syncCart(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody SyncCartRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã đồng bộ giỏ hàng.",
                userCartService.syncCart(userId, request != null ? request.getItems() : List.of())
        ));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clearCart(
            @RequestHeader(value = "X-User-Id", required = false) String userId
    ) {
        userCartService.clearCart(userId);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa giỏ hàng.", null));
    }
}


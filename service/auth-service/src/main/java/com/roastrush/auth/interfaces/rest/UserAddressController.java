package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.UpsertUserAddressRequest;
import com.roastrush.auth.application.dto.UserAddressDto;
import com.roastrush.auth.application.service.UserAddressService;
import com.roastrush.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users/addresses")
@RequiredArgsConstructor
public class UserAddressController {

    private final UserAddressService userAddressService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserAddressDto>>> listAddresses(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(userAddressService.listAddresses(authentication.getName())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<UserAddressDto>> createAddress(
            Authentication authentication,
            @Valid @RequestBody UpsertUserAddressRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã thêm địa chỉ giao hàng mới.",
                userAddressService.createAddress(authentication.getName(), request)
        ));
    }

    @PutMapping("/{addressId}")
    public ResponseEntity<ApiResponse<UserAddressDto>> updateAddress(
            Authentication authentication,
            @PathVariable String addressId,
            @Valid @RequestBody UpsertUserAddressRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật địa chỉ giao hàng.",
                userAddressService.updateAddress(authentication.getName(), addressId, request)
        ));
    }

    @PatchMapping("/{addressId}/default")
    public ResponseEntity<ApiResponse<List<UserAddressDto>>> setDefaultAddress(
            Authentication authentication,
            @PathVariable String addressId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã đặt địa chỉ giao hàng mặc định.",
                userAddressService.setDefaultAddress(authentication.getName(), addressId)
        ));
    }

    @DeleteMapping("/{addressId}")
    public ResponseEntity<ApiResponse<List<UserAddressDto>>> deleteAddress(
            Authentication authentication,
            @PathVariable String addressId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã xóa địa chỉ khỏi sổ địa chỉ.",
                userAddressService.deleteAddress(authentication.getName(), addressId)
        ));
    }
}


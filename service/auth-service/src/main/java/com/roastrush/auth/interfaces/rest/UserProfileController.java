package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.ChangePasswordRequest;
import com.roastrush.auth.application.dto.UpdateProfileRequest;
import com.roastrush.auth.application.dto.UserProfileDto;
import com.roastrush.auth.application.service.AuthApplicationService;
import com.roastrush.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserProfileController {

    private final AuthApplicationService authApplicationService;

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        UserProfileDto updated = authApplicationService.updateProfile(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật hồ sơ thành công.", updated));
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authApplicationService.changePassword(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Đổi mật khẩu thành công. Vui lòng đăng nhập lại.", null));
    }
}


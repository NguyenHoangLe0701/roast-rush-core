package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.ChangePasswordRequest;
import com.roastrush.auth.application.dto.UpdateProfileRequest;
import com.roastrush.auth.application.dto.UserProfileDto;
import com.roastrush.auth.application.dto.UserSessionDto;
import com.roastrush.auth.application.service.AuthApplicationService;
import com.roastrush.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<List<UserSessionDto>>> listSessions(
            Authentication authentication,
            @RequestHeader(value = "X-Refresh-Token", required = false) String currentRefreshToken
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                authApplicationService.listActiveSessions(authentication.getName(), currentRefreshToken)
        ));
    }

    @DeleteMapping("/sessions/others")
    public ResponseEntity<ApiResponse<Integer>> revokeOtherSessions(
            Authentication authentication,
            @RequestHeader(value = "X-Refresh-Token", required = false) String currentRefreshToken
    ) {
        int revoked = authApplicationService.revokeOtherSessions(authentication.getName(), currentRefreshToken);
        return ResponseEntity.ok(ApiResponse.ok("Đã thu hồi " + revoked + " phiên đăng nhập khác.", revoked));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            Authentication authentication,
            @PathVariable String sessionId
    ) {
        authApplicationService.revokeSession(authentication.getName(), sessionId);
        return ResponseEntity.ok(ApiResponse.ok("Đã thu hồi phiên đăng nhập trên thiết bị.", null));
    }
}


package com.roastrush.order.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import com.roastrush.order.application.dto.AdminAuditLogDto;
import com.roastrush.order.application.dto.CreateAuditLogRequest;
import com.roastrush.order.application.service.AdminAuditLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AdminAuditLogService adminAuditLogService;

    @GetMapping("/admin/audit-logs")
    public ResponseEntity<ApiResponse<PageResponse<AdminAuditLogDto>>> listAuditLogsPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String action
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adminAuditLogService.listAuditLogsPage(page, size, keyword, targetType, action)
        ));
    }

    @PostMapping("/internal/audit-logs")
    public ResponseEntity<ApiResponse<AdminAuditLogDto>> createInternalAuditLog(
            @Valid @RequestBody CreateAuditLogRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu nhật ký thao tác quản trị.",
                adminAuditLogService.recordFromInternal(request)
        ));
    }
}


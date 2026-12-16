package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.CreateCustomerRequest;
import com.roastrush.auth.application.dto.CustomerMemberDto;
import com.roastrush.auth.application.dto.UpdateTierStatusRequest;
import com.roastrush.auth.application.service.CustomerCrmApplicationService;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.infrastructure.client.AdminAuditClient;
import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/customers")
@RequiredArgsConstructor
public class AdminCustomerController {

    private final CustomerCrmApplicationService customerCrmApplicationService;
    private final AdminAuditClient adminAuditClient;

    @GetMapping(params = "!page")
    public ResponseEntity<ApiResponse<List<CustomerMemberDto>>> listCustomers() {
        return ResponseEntity.ok(ApiResponse.ok(customerCrmApplicationService.listCustomers()));
    }

    @GetMapping(params = "page")
    public ResponseEntity<ApiResponse<PageResponse<CustomerMemberDto>>> listCustomersPage(
            @RequestParam int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) MemberTier tier,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "SPENT_DESC") String sort
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                customerCrmApplicationService.listCustomersPage(page, size, keyword, tier, status, sort)
        ));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCustomersCsv(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) MemberTier tier,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "SPENT_DESC") String sort
    ) {
        byte[] csvBytes = customerCrmApplicationService.exportCustomersCsv(keyword, tier, status, sort);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"roastrush-customers.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerMemberDto>> createCustomer(
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        CustomerMemberDto created = customerCrmApplicationService.createCustomer(request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "CUSTOMER_CREATED",
                "CUSTOMER",
                created.getId(),
                "Tạo mới hội viên " + created.getEmail() + " (hạng " + created.getTier() + ")",
                null,
                "tier=" + created.getTier() + ",status=" + created.getStatus()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo hội viên mới.", created));
    }

    @PatchMapping("/{customerId}/tier-status")
    public ResponseEntity<ApiResponse<CustomerMemberDto>> updateTierAndStatus(
            @PathVariable String customerId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail,
            @Valid @RequestBody UpdateTierStatusRequest request
    ) {
        CustomerMemberDto updated = customerCrmApplicationService.updateTierAndStatus(customerId, request);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "CUSTOMER_TIER_STATUS_UPDATED",
                "CUSTOMER",
                customerId,
                "Cập nhật hội viên " + updated.getEmail() + " -> hạng " + updated.getTier() + ", trạng thái " + updated.getStatus(),
                null,
                "tier=" + updated.getTier() + ",status=" + updated.getStatus()
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật hạng thẻ và trạng thái.", updated));
    }
}


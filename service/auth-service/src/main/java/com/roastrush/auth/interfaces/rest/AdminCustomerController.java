package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.CreateCustomerRequest;
import com.roastrush.auth.application.dto.CustomerMemberDto;
import com.roastrush.auth.application.dto.UpdateTierStatusRequest;
import com.roastrush.auth.application.service.CustomerCrmApplicationService;
import com.roastrush.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/customers")
@RequiredArgsConstructor
public class AdminCustomerController {

    private final CustomerCrmApplicationService customerCrmApplicationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerMemberDto>>> listCustomers() {
        return ResponseEntity.ok(ApiResponse.ok(customerCrmApplicationService.listCustomers()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerMemberDto>> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        CustomerMemberDto created = customerCrmApplicationService.createCustomer(request);
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo hội viên mới.", created));
    }

    @PatchMapping("/{customerId}/tier-status")
    public ResponseEntity<ApiResponse<CustomerMemberDto>> updateTierAndStatus(
            @PathVariable String customerId,
            @Valid @RequestBody UpdateTierStatusRequest request
    ) {
        CustomerMemberDto updated = customerCrmApplicationService.updateTierAndStatus(customerId, request);
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật hạng thẻ và trạng thái.", updated));
    }
}


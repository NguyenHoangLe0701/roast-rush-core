package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.CustomerMemberDto;
import com.roastrush.auth.application.dto.OrderEmailNotificationRequest;
import com.roastrush.auth.application.dto.RecordPurchaseRequest;
import com.roastrush.auth.application.service.CustomerCrmApplicationService;
import com.roastrush.auth.application.service.EmailNotificationService;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service endpoints. Not exposed through api-gateway routes (only reachable inside the backend network).
 */
@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
public class InternalCustomerController {

    private final CustomerCrmApplicationService customerCrmApplicationService;
    private final UserRepository userRepository;
    private final EmailNotificationService emailNotificationService;

    @PostMapping("/customers/{userId}/purchases")
    public ResponseEntity<ApiResponse<CustomerMemberDto>> recordPurchase(
            @PathVariable String userId,
            @Valid @RequestBody RecordPurchaseRequest request
    ) {
        CustomerMemberDto updated = customerCrmApplicationService.recordPurchase(userId, request.getAmountVnd());
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận chi tiêu & cập nhật hạng thành viên.", updated));
    }

    @PostMapping("/notifications/order-email")
    public ResponseEntity<ApiResponse<Void>> sendOrderEmail(
            @Valid @RequestBody OrderEmailNotificationRequest request
    ) {
        userRepository.findById(request.getUserId()).ifPresent(user ->
                emailNotificationService.sendOrderStatusEmail(
                        user.getEmail(),
                        user.getFullName(),
                        request.getOrderCode(),
                        request.getAmountVnd(),
                        request.getEventType()
                )
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã xử lý gửi email thông báo đơn hàng.", null));
    }
}


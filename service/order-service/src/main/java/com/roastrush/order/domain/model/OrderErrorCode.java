package com.roastrush.order.domain.model;

import com.roastrush.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum OrderErrorCode implements ErrorCode {

    ORDER_NOT_FOUND("ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.", HttpStatus.NOT_FOUND),
    ORDER_FORBIDDEN("ORDER_FORBIDDEN", "Bạn không có quyền thao tác trên đơn hàng này.", HttpStatus.FORBIDDEN),
    ORDER_CANNOT_CANCEL("ORDER_CANNOT_CANCEL", "Không thể hủy đơn hàng ở trạng thái hiện tại.", HttpStatus.CONFLICT),
    ORDER_INVALID_STATE("ORDER_INVALID_STATE", "Đơn hàng không ở trạng thái chờ thanh toán.", HttpStatus.CONFLICT),
    ORDER_PRICING_FAILED("ORDER_PRICING_FAILED", "Không thể xác thực giá hoặc tồn kho sản phẩm từ hệ thống.", HttpStatus.CONFLICT),
    RESERVATION_NOT_FOUND("RESERVATION_NOT_FOUND", "Không tìm thấy phiên giữ chỗ Flash Sale.", HttpStatus.NOT_FOUND),
    RESERVATION_ALREADY_FINALIZED("RESERVATION_ALREADY_FINALIZED", "Phiên giữ chỗ này đã hoàn tất hoặc đã hết hạn.", HttpStatus.CONFLICT);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


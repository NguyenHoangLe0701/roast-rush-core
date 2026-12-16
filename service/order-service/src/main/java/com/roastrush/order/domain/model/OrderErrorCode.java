package com.roastrush.order.domain.model;

import com.roastrush.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum OrderErrorCode implements ErrorCode {

    ORDER_NOT_FOUND("ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.", HttpStatus.NOT_FOUND),
    RESERVATION_NOT_FOUND("RESERVATION_NOT_FOUND", "Không tìm thấy phiên giữ chỗ Flash Sale.", HttpStatus.NOT_FOUND),
    RESERVATION_ALREADY_FINALIZED("RESERVATION_ALREADY_FINALIZED", "Phiên giữ chỗ này đã hoàn tất hoặc đã hết hạn.", HttpStatus.CONFLICT);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


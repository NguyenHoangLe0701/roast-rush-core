package com.roastrush.payment.domain.model;

import com.roastrush.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PaymentErrorCode implements ErrorCode {

    PAYMENT_INVALID_SIGNATURE("PAYMENT_INVALID_SIGNATURE", "Chữ ký xác thực Webhook HMAC không hợp lệ.", HttpStatus.UNAUTHORIZED),
    PAYMENT_PROVIDER_DISABLED("PAYMENT_PROVIDER_DISABLED", "Cổng thanh toán này hiện đang tạm ngưng bởi Quản trị viên.", HttpStatus.BAD_REQUEST),
    PAYMENT_ORDER_NOT_PAYABLE("PAYMENT_ORDER_NOT_PAYABLE", "Đơn hàng không ở trạng thái chờ thanh toán hoặc đã hết hạn.", HttpStatus.CONFLICT),
    PAYMENT_AMOUNT_MISMATCH("PAYMENT_AMOUNT_MISMATCH", "Số tiền thanh toán không khớp với tổng tiền đơn hàng.", HttpStatus.BAD_REQUEST),
    PAYMENT_NOT_FOUND("PAYMENT_NOT_FOUND", "Không tìm thấy thông tin giao dịch thanh toán cho đơn hàng.", HttpStatus.NOT_FOUND),
    PAYMENT_CANNOT_REFUND("PAYMENT_CANNOT_REFUND", "Chỉ có thể hoàn tiền cho giao dịch đã thanh toán thành công.", HttpStatus.CONFLICT);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


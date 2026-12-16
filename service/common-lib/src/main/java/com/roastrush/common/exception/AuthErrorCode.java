package com.roastrush.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {

    AUTH_EMAIL_ALREADY_EXISTS("AUTH_EMAIL_ALREADY_EXISTS", "Email này đã được đăng ký trong hệ thống.", HttpStatus.CONFLICT),
    AUTH_INVALID_CREDENTIALS("AUTH_INVALID_CREDENTIALS", "Email hoặc mật khẩu không chính xác.", HttpStatus.UNAUTHORIZED),
    AUTH_ACCOUNT_LOCKED("AUTH_ACCOUNT_LOCKED", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ Quản trị viên.", HttpStatus.FORBIDDEN),
    AUTH_USER_NOT_FOUND("AUTH_USER_NOT_FOUND", "Không tìm thấy thông tin tài khoản.", HttpStatus.NOT_FOUND),
    AUTH_UNAUTHORIZED("AUTH_UNAUTHORIZED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.", HttpStatus.UNAUTHORIZED),
    AUTH_REFRESH_TOKEN_INVALID("AUTH_REFRESH_TOKEN_INVALID", "Phiên làm việc đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.", HttpStatus.UNAUTHORIZED),
    AUTH_PASSWORD_MISMATCH("AUTH_PASSWORD_MISMATCH", "Mật khẩu hiện tại không chính xác.", HttpStatus.BAD_REQUEST),
    AUTH_PASSWORD_SAME_AS_OLD("AUTH_PASSWORD_SAME_AS_OLD", "Mật khẩu mới phải khác mật khẩu hiện tại.", HttpStatus.BAD_REQUEST),
    AUTH_RESET_OTP_INVALID("AUTH_RESET_OTP_INVALID", "Mã xác thực OTP không hợp lệ hoặc đã hết hạn.", HttpStatus.BAD_REQUEST),
    AUTH_RATE_LIMITED("AUTH_RATE_LIMITED", "Bạn thao tác quá nhiều lần. Vui lòng thử lại sau ít phút.", HttpStatus.TOO_MANY_REQUESTS),
    ADDRESS_NOT_FOUND("ADDRESS_NOT_FOUND", "Không tìm thấy địa chỉ giao hàng.", HttpStatus.NOT_FOUND);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


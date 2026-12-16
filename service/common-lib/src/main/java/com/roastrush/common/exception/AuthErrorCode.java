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
    AUTH_UNAUTHORIZED("AUTH_UNAUTHORIZED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.", HttpStatus.UNAUTHORIZED);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


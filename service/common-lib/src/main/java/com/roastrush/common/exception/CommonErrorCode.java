package com.roastrush.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum CommonErrorCode implements ErrorCode {

    BAD_REQUEST("COMMON_BAD_REQUEST", "Yêu cầu không hợp lệ.", HttpStatus.BAD_REQUEST),
    VALIDATION_FAILED("COMMON_VALIDATION_FAILED", "Dữ liệu đầu vào chưa hợp lệ.", HttpStatus.BAD_REQUEST),
    NOT_FOUND("COMMON_NOT_FOUND", "Không tìm thấy tài nguyên yêu cầu.", HttpStatus.NOT_FOUND),
    FORBIDDEN("COMMON_FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED("COMMON_UNAUTHENTICATED", "Vui lòng đăng nhập để tiếp tục.", HttpStatus.UNAUTHORIZED),
    INTERNAL_ERROR("COMMON_INTERNAL_ERROR", "Lỗi hệ thống nội bộ. Vui lòng thử lại sau.", HttpStatus.INTERNAL_SERVER_ERROR);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


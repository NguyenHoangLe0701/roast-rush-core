package com.roastrush.product.domain.model;

import com.roastrush.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ProductErrorCode implements ErrorCode {

    PRODUCT_NOT_FOUND("PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm hạt cà phê.", HttpStatus.NOT_FOUND),
    PRODUCT_OUT_OF_STOCK("PRODUCT_OUT_OF_STOCK", "Sản phẩm không đủ số lượng tồn kho.", HttpStatus.CONFLICT),
    FLASH_SALE_ITEM_NOT_FOUND("FLASH_SALE_ITEM_NOT_FOUND", "Không tìm thấy suất Flash Sale.", HttpStatus.NOT_FOUND),
    FLASH_SALE_SOLD_OUT("FLASH_SALE_SOLD_OUT", "Rất tiếc, suất Flash Sale đã hết hàng.", HttpStatus.CONFLICT),
    FLASH_SALE_QUOTA_EXCEEDED("FLASH_SALE_QUOTA_EXCEEDED", "Bạn đã vượt quá giới hạn số túi tối đa cho mỗi khách hàng.", HttpStatus.CONFLICT),
    VOUCHER_INVALID("VOUCHER_INVALID", "Mã giảm giá không tồn tại hoặc không đủ điều kiện áp dụng.", HttpStatus.BAD_REQUEST);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


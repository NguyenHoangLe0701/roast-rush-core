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
    PRODUCT_INVALID_IMAGE("PRODUCT_INVALID_IMAGE", "Tệp ảnh không hợp lệ (chỉ hỗ trợ JPG, PNG, WEBP, GIF tối đa 5MB).", HttpStatus.BAD_REQUEST),
    SKU_NOT_FOUND("SKU_NOT_FOUND", "Không tìm thấy biến thể SKU của sản phẩm.", HttpStatus.NOT_FOUND),
    SKU_CODE_DUPLICATE("SKU_CODE_DUPLICATE", "Mã SKU này đã tồn tại trong hệ thống.", HttpStatus.CONFLICT),
    SKU_CANNOT_DELETE_LAST("SKU_CANNOT_DELETE_LAST", "Sản phẩm phải giữ lại ít nhất 1 biến thể SKU đang hoạt động.", HttpStatus.BAD_REQUEST),
    CAMPAIGN_NOT_FOUND("CAMPAIGN_NOT_FOUND", "Không tìm thấy chiến dịch Flash Sale.", HttpStatus.NOT_FOUND),
    CAMPAIGN_INVALID_TIME_RANGE("CAMPAIGN_INVALID_TIME_RANGE", "Thời gian kết thúc chiến dịch phải sau thời gian bắt đầu.", HttpStatus.BAD_REQUEST),
    FLASH_SALE_ITEM_NOT_FOUND("FLASH_SALE_ITEM_NOT_FOUND", "Không tìm thấy suất Flash Sale.", HttpStatus.NOT_FOUND),
    FLASH_SALE_SOLD_OUT("FLASH_SALE_SOLD_OUT", "Rất tiếc, suất Flash Sale đã hết hàng.", HttpStatus.CONFLICT),
    FLASH_SALE_QUOTA_EXCEEDED("FLASH_SALE_QUOTA_EXCEEDED", "Bạn đã vượt quá giới hạn số túi tối đa cho mỗi khách hàng.", HttpStatus.CONFLICT),
    VOUCHER_INVALID("VOUCHER_INVALID", "Mã giảm giá không tồn tại hoặc không đủ điều kiện áp dụng.", HttpStatus.BAD_REQUEST),
    REVIEW_NOT_FOUND("REVIEW_NOT_FOUND", "Không tìm thấy đánh giá sản phẩm.", HttpStatus.NOT_FOUND),
    REVIEW_UNAUTHORIZED("REVIEW_UNAUTHORIZED", "Vui lòng đăng nhập để gửi đánh giá sản phẩm.", HttpStatus.UNAUTHORIZED);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
}


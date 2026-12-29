package com.nhom9.yeucau.exception;

/**
 * Ngoại lệ ném ra khi dữ liệu người dùng nhập không hợp lệ
 * (ví dụ: bỏ trống tên khách hàng, hạn chót trước ngày yêu cầu...).
 * Thông điệp được viết bằng tiếng Việt để hiển thị trực tiếp lên GUI.
 */
public class ValidationException extends Exception {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}

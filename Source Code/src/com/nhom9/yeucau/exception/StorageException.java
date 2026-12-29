package com.nhom9.yeucau.exception;

/**
 * Ngoại lệ khi đọc / ghi file dữ liệu thất bại
 * (không có quyền ghi, ổ đĩa đầy, file bị khoá...).
 */
public class StorageException extends Exception {
    private static final long serialVersionUID = 1L;

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}

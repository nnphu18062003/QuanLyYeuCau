package com.nhom9.yeucau.model;

/**
 * Trạng thái xử lý của một yêu cầu.
 * CHO_XU_LY và DANG_XU_LY đều được coi là "còn tồn đọng".
 */
public enum RequestStatus {
    CHO_XU_LY("Chờ xử lý"),
    DANG_XU_LY("Đang xử lý"),
    HOAN_THANH("Hoàn thành");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Yêu cầu chưa hoàn thành thì vẫn còn tồn đọng. */
    public boolean isPending() {
        return this != HOAN_THANH;
    }

    @Override
    public String toString() {
        return label;
    }
}

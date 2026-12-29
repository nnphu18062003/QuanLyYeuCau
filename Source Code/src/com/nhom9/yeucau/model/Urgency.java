package com.nhom9.yeucau.model;

/**
 * Mức độ cấp bách của một yêu cầu.
 * Mỗi mức có một "level" (số càng lớn càng gấp) dùng để sắp xếp ưu tiên.
 * Có 5 mức, từ Thấp (1) đến Khẩn cấp (5).
 */
public enum Urgency {
    THAP("Thấp", 1),
    TRUNG_BINH("Trung bình", 2),
    CAO("Cao", 3),
    RAT_CAO("Rất cao", 4),
    KHAN_CAP("Khẩn cấp", 5);

    private final String label;
    private final int level;

    Urgency(String label, int level) {
        this.label = label;
        this.level = level;
    }

    public String getLabel() {
        return label;
    }

    public int getLevel() {
        return level;
    }

    /** Yêu cầu có mức Cao, Rất cao hoặc Khẩn cấp được coi là "ưu tiên cao". */
    public boolean isHighPriority() {
        return level >= CAO.level;
    }

    /** Tăng thêm {@code steps} mức, tối đa là Khẩn cấp. */
    public Urgency raise(long steps) {
        Urgency[] all = values();
        long index = Math.min(ordinal() + Math.max(steps, 0), all.length - 1);
        return all[(int) index];
    }

    /** Hiển thị nhãn tiếng Việt trong ComboBox / bảng. */
    @Override
    public String toString() {
        return label;
    }
}

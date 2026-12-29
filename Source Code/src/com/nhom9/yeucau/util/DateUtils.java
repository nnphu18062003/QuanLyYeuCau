package com.nhom9.yeucau.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * Các hàm tiện ích xử lý ngày giờ.
 */
public final class DateUtils {

    /** Định dạng hiển thị trên giao diện: 29/10/2026 14:30 */
    public static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Định dạng lưu file (ISO), ví dụ 2026-10-29T14:30:00 */
    public static final DateTimeFormatter STORAGE = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private DateUtils() {
    }

    public static String format(LocalDateTime time) {
        return time == null ? "" : time.format(DISPLAY);
    }

    /** Chuyển java.util.Date (dùng trong JSpinner) sang LocalDateTime, bỏ phần giây. */
    public static LocalDateTime fromDate(Date date) {
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                .withSecond(0).withNano(0);
    }

    /** Chuyển LocalDateTime sang java.util.Date để đặt giá trị cho JSpinner. */
    public static Date toDate(LocalDateTime time) {
        return Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Mô tả thời gian còn lại / đã trễ so với hạn chót, ví dụ "còn 2 ngày 3 giờ" hoặc "trễ 45 phút".
     */
    public static String remaining(LocalDateTime now, LocalDateTime deadline) {
        long minutes = java.time.Duration.between(now, deadline).toMinutes();
        boolean late = minutes < 0;
        minutes = Math.abs(minutes);
        long days = minutes / (60 * 24);
        long hours = (minutes / 60) % 24;
        long mins = minutes % 60;
        StringBuilder sb = new StringBuilder(late ? "trễ " : "còn ");
        if (days > 0) {
            sb.append(days).append(" ngày ");
        }
        if (hours > 0) {
            sb.append(hours).append(" giờ ");
        }
        if (days == 0 && (mins > 0 || hours == 0)) {
            sb.append(mins).append(" phút");
        }
        return sb.toString().trim();
    }
}

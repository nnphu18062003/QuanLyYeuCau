package com.nhom9.yeucau.model;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Lớp mô tả một yêu cầu xử lý của khách hàng.
 *
 * - id và requestDate được hệ thống tự gán khi tạo, không thể sửa (final).
 * - Các thông tin còn lại có thể cập nhật qua RequestManager.
 */
public class CustomerRequest {

    private final int id;                    // Mã yêu cầu duy nhất, tự tăng
    private final LocalDateTime requestDate; // Thời điểm nhập yêu cầu (tự gán)
    private String customerName;             // Tên khách hàng
    private String phone;                    // Số điện thoại liên hệ (có thể trống)
    private String content;                  // Nội dung yêu cầu
    private LocalDateTime deadline;          // Hạn chót xử lý
    private Urgency urgency;                 // Mức độ cấp bách
    private RequestStatus status;            // Trạng thái xử lý
    private LocalDateTime completedDate;     // Thời điểm hoàn thành (null nếu chưa xong)

    public CustomerRequest(int id, LocalDateTime requestDate, String customerName, String phone,
                           String content, LocalDateTime deadline, Urgency urgency,
                           RequestStatus status, LocalDateTime completedDate) {
        this.id = id;
        this.requestDate = requestDate;
        this.customerName = customerName;
        this.phone = phone == null ? "" : phone;
        this.content = content;
        this.deadline = deadline;
        this.urgency = urgency;
        this.status = status;
        this.completedDate = completedDate;
    }

    /** Mã hiển thị dạng YC0001, YC0002, ... */
    public String getCode() {
        return String.format("YC%04d", id);
    }

    /**
     * Yêu cầu bị quá hạn khi chưa hoàn thành và thời điểm hiện tại đã vượt hạn chót.
     */
    public boolean isOverdue(LocalDateTime now) {
        return status.isPending() && now.isAfter(deadline);
    }

    /** Số ngày trọn vẹn đã trễ hạn chót (0 nếu chưa quá hạn hoặc đã hoàn thành). */
    public long overdueDays(LocalDateTime now) {
        return isOverdue(now) ? Duration.between(deadline, now).toDays() : 0;
    }

    /**
     * Mức cấp bách thực tế: cứ trễ hạn chót thêm 1 ngày thì tăng 1 mức so với mức đã nhập,
     * tối đa là Khẩn cấp. Mức gốc (getUrgency) không bị thay đổi nên khi gia hạn
     * hoặc hoàn thành, yêu cầu tự trở về mức ban đầu.
     */
    public Urgency getEffectiveUrgency(LocalDateTime now) {
        return urgency.raise(overdueDays(now));
    }

    /** Nhãn mức độ để hiển thị, kèm mức gốc nếu đã bị tăng do trễ hạn, ví dụ "Rất cao (↑ từ Cao)". */
    public String urgencyLabel(LocalDateTime now) {
        Urgency effective = getEffectiveUrgency(now);
        if (effective == urgency) {
            return urgency.getLabel();
        }
        return effective.getLabel() + " (↑ từ " + urgency.getLabel() + ")";
    }

    /** Yêu cầu tồn đọng có mức ưu tiên cao (Cao / Rất cao / Khẩn cấp). */
    public boolean isHighPriorityPending() {
        return status.isPending() && urgency.isHighPriority();
    }

    /** Yêu cầu cần cảnh báo: quá hạn HOẶC tồn đọng ưu tiên cao. */
    public boolean needsAlert(LocalDateTime now) {
        return isOverdue(now) || isHighPriorityPending();
    }

    // ----- Getter / Setter -----

    public int getId() { return id; }

    public LocalDateTime getRequestDate() { return requestDate; }

    public String getCustomerName() { return customerName; }

    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getPhone() { return phone; }

    public void setPhone(String phone) { this.phone = phone == null ? "" : phone; }

    public String getContent() { return content; }

    public void setContent(String content) { this.content = content; }

    public LocalDateTime getDeadline() { return deadline; }

    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }

    public Urgency getUrgency() { return urgency; }

    public void setUrgency(Urgency urgency) { this.urgency = urgency; }

    public RequestStatus getStatus() { return status; }

    public void setStatus(RequestStatus status) { this.status = status; }

    public LocalDateTime getCompletedDate() { return completedDate; }

    public void setCompletedDate(LocalDateTime completedDate) { this.completedDate = completedDate; }

    @Override
    public String toString() {
        return getCode() + " - " + customerName;
    }
}

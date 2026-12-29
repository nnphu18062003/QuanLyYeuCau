package com.nhom9.yeucau.service;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.exception.ValidationException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.model.RequestStatus;
import com.nhom9.yeucau.model.Urgency;
import com.nhom9.yeucau.storage.RequestRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Lớp nghiệp vụ trung tâm: thêm / sửa / xoá / tìm kiếm yêu cầu, cấp mã tự động,
 * kiểm tra dữ liệu, sắp xếp ưu tiên và phát hiện yêu cầu cần cảnh báo.
 *
 * Mọi thay đổi đều được lưu ngay xuống file thông qua RequestRepository.
 */
public class RequestManager {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_CONTENT_LENGTH = 1000;

    private final RequestRepository repository;
    private final Clock clock;               // Cho phép giả lập thời gian khi kiểm thử
    private final List<CustomerRequest> requests = new ArrayList<CustomerRequest>();
    private int nextId = 1;                  // Mã sẽ cấp cho yêu cầu kế tiếp

    public RequestManager(RequestRepository repository) {
        this(repository, Clock.systemDefaultZone());
    }

    public RequestManager(RequestRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Thời điểm hiện tại (đã bỏ giây cho gọn). */
    public LocalDateTime now() {
        return LocalDateTime.now(clock).withSecond(0).withNano(0);
    }

    /** Nạp dữ liệu từ file. Trả về số dòng lỗi đã bỏ qua. */
    public int load() throws StorageException {
        RequestRepository.LoadResult result = repository.load();
        requests.clear();
        requests.addAll(result.requests);
        nextId = result.nextId;
        return repository.getSkippedLines();
    }

    private void persist() throws StorageException {
        repository.save(requests, nextId);
    }

    // =====================================================================
    //  Thêm / sửa / xoá
    // =====================================================================

    /**
     * Thêm yêu cầu mới. Mã và ngày yêu cầu được hệ thống tự gán.
     *
     * @return yêu cầu vừa tạo
     */
    public CustomerRequest addRequest(String customerName, String phone, String content,
                                      LocalDateTime deadline, Urgency urgency)
            throws ValidationException, StorageException {
        LocalDateTime now = now();
        String name = validateName(customerName);
        String cleanPhone = validatePhone(phone);
        String cleanContent = validateContent(content);
        validateDeadline(deadline, now);
        if (urgency == null) {
            throw new ValidationException("Vui lòng chọn mức độ cấp bách.");
        }

        CustomerRequest r = new CustomerRequest(nextId, now, name, cleanPhone, cleanContent,
                deadline, urgency, RequestStatus.CHO_XU_LY, null);
        requests.add(r);
        nextId++;
        try {
            persist();
        } catch (StorageException e) {
            // Ghi file lỗi -> hoàn tác để bộ nhớ và file luôn khớp nhau
            requests.remove(r);
            nextId--;
            throw e;
        }
        return r;
    }

    /**
     * Cập nhật thông tin một yêu cầu (không đổi mã và ngày yêu cầu).
     * Hạn chót khi sửa chỉ cần sau ngày yêu cầu (cho phép gia hạn yêu cầu đã quá hạn).
     */
    public void updateRequest(int id, String customerName, String phone, String content,
                              LocalDateTime deadline, Urgency urgency, RequestStatus status)
            throws ValidationException, StorageException {
        CustomerRequest r = findById(id);
        if (r == null) {
            throw new ValidationException("Không tìm thấy yêu cầu có mã " + id + ".");
        }
        String name = validateName(customerName);
        String cleanPhone = validatePhone(phone);
        String cleanContent = validateContent(content);
        if (deadline == null) {
            throw new ValidationException("Vui lòng nhập hạn chót xử lý.");
        }
        if (!deadline.isAfter(r.getRequestDate())) {
            throw new ValidationException("Hạn chót phải sau ngày yêu cầu ("
                    + com.nhom9.yeucau.util.DateUtils.format(r.getRequestDate()) + ").");
        }
        if (urgency == null || status == null) {
            throw new ValidationException("Vui lòng chọn mức độ cấp bách và trạng thái.");
        }

        // Lưu lại giá trị cũ để hoàn tác nếu ghi file thất bại
        CustomerRequest backup = copy(r);
        r.setCustomerName(name);
        r.setPhone(cleanPhone);
        r.setContent(cleanContent);
        r.setDeadline(deadline);
        r.setUrgency(urgency);
        applyStatus(r, status);
        try {
            persist();
        } catch (StorageException e) {
            restore(r, backup);
            throw e;
        }
    }

    /** Đổi nhanh trạng thái (nút "Đang xử lý" / "Hoàn thành"). */
    public void changeStatus(int id, RequestStatus status) throws ValidationException, StorageException {
        CustomerRequest r = findById(id);
        if (r == null) {
            throw new ValidationException("Không tìm thấy yêu cầu có mã " + id + ".");
        }
        CustomerRequest backup = copy(r);
        applyStatus(r, status);
        try {
            persist();
        } catch (StorageException e) {
            restore(r, backup);
            throw e;
        }
    }

    /** Xoá yêu cầu. Mã đã xoá sẽ không bao giờ được cấp lại. */
    public void deleteRequest(int id) throws ValidationException, StorageException {
        CustomerRequest r = findById(id);
        if (r == null) {
            throw new ValidationException("Không tìm thấy yêu cầu có mã " + id + ".");
        }
        int index = requests.indexOf(r);
        requests.remove(r);
        try {
            persist();
        } catch (StorageException e) {
            requests.add(index, r);
            throw e;
        }
    }

    /** Ghi nhận thời điểm hoàn thành khi chuyển sang / rời khỏi trạng thái Hoàn thành. */
    private void applyStatus(CustomerRequest r, RequestStatus status) {
        if (status == RequestStatus.HOAN_THANH && r.getStatus() != RequestStatus.HOAN_THANH) {
            r.setCompletedDate(now());
        } else if (status != RequestStatus.HOAN_THANH) {
            r.setCompletedDate(null);
        }
        r.setStatus(status);
    }

    private static CustomerRequest copy(CustomerRequest r) {
        return new CustomerRequest(r.getId(), r.getRequestDate(), r.getCustomerName(), r.getPhone(),
                r.getContent(), r.getDeadline(), r.getUrgency(), r.getStatus(), r.getCompletedDate());
    }

    private static void restore(CustomerRequest target, CustomerRequest backup) {
        target.setCustomerName(backup.getCustomerName());
        target.setPhone(backup.getPhone());
        target.setContent(backup.getContent());
        target.setDeadline(backup.getDeadline());
        target.setUrgency(backup.getUrgency());
        target.setStatus(backup.getStatus());
        target.setCompletedDate(backup.getCompletedDate());
    }

    // =====================================================================
    //  Kiểm tra dữ liệu đầu vào
    // =====================================================================

    private String validateName(String name) throws ValidationException {
        String n = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) {
            throw new ValidationException("Tên khách hàng không được để trống.");
        }
        if (n.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Tên khách hàng tối đa " + MAX_NAME_LENGTH + " ký tự.");
        }
        // Cho phép chữ (có dấu), số (tên công ty, ví dụ "Công ty 3M") và một số ký tự . , ' - & ( )
        if (!n.matches("[\\p{L}\\p{N} .,'&()-]+")) {
            throw new ValidationException("Tên khách hàng chứa ký tự không hợp lệ (chỉ dùng chữ, số, khoảng trắng và . , ' - & ( ) ).");
        }
        return n;
    }

    /** Số điện thoại không bắt buộc; nếu nhập thì phải gồm 9-11 chữ số (cho phép +84, dấu cách, '.'). */
    private String validatePhone(String phone) throws ValidationException {
        String p = phone == null ? "" : phone.trim();
        if (p.isEmpty()) {
            return "";
        }
        String digits = p.replaceAll("[\\s.]", "");
        if (digits.startsWith("+84")) {
            digits = "0" + digits.substring(3);
        }
        if (!digits.matches("\\d{9,11}")) {
            throw new ValidationException("Số điện thoại không hợp lệ (cần 9-11 chữ số, ví dụ 0901234567).");
        }
        return digits;
    }

    private String validateContent(String content) throws ValidationException {
        String c = content == null ? "" : content.trim();
        if (c.isEmpty()) {
            throw new ValidationException("Nội dung yêu cầu không được để trống.");
        }
        if (c.length() > MAX_CONTENT_LENGTH) {
            throw new ValidationException("Nội dung yêu cầu tối đa " + MAX_CONTENT_LENGTH + " ký tự.");
        }
        return c;
    }

    private void validateDeadline(LocalDateTime deadline, LocalDateTime now) throws ValidationException {
        if (deadline == null) {
            throw new ValidationException("Vui lòng nhập hạn chót xử lý.");
        }
        if (!deadline.isAfter(now)) {
            throw new ValidationException("Hạn chót phải sau thời điểm hiện tại.");
        }
        if (deadline.isAfter(now.plusYears(5))) {
            throw new ValidationException("Hạn chót không được quá 5 năm kể từ hôm nay.");
        }
    }

    // =====================================================================
    //  Truy vấn, sắp xếp, cảnh báo
    // =====================================================================

    public CustomerRequest findById(int id) {
        for (CustomerRequest r : requests) {
            if (r.getId() == id) {
                return r;
            }
        }
        return null;
    }

    public int getNextId() {
        return nextId;
    }

    /** Toàn bộ yêu cầu, đã sắp xếp theo thứ tự ưu tiên. */
    public List<CustomerRequest> getAllSorted() {
        return search("", null);
    }

    /**
     * Tìm kiếm theo từ khoá (mã, tên KH, SĐT, nội dung) và lọc theo trạng thái (null = tất cả).
     * Kết quả luôn được sắp xếp theo thứ tự ưu tiên.
     */
    public List<CustomerRequest> search(String keyword, RequestStatus statusFilter) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<CustomerRequest> result = new ArrayList<CustomerRequest>();
        for (CustomerRequest r : requests) {
            if (statusFilter != null && r.getStatus() != statusFilter) {
                continue;
            }
            if (!kw.isEmpty()) {
                String haystack = (r.getCode() + " " + r.getId() + " " + r.getCustomerName() + " "
                        + r.getPhone() + " " + r.getContent()).toLowerCase(Locale.ROOT);
                if (!haystack.contains(kw)) {
                    continue;
                }
            }
            result.add(r);
        }
        Collections.sort(result, priorityComparator(now()));
        return result;
    }

    /**
     * Nhóm ưu tiên (số nhỏ đứng trên):
     * 0 = quá hạn, 1 = tồn đọng ưu tiên cao, 2 = tồn đọng khác, 3 = đã hoàn thành.
     */
    public static int priorityGroup(CustomerRequest r, LocalDateTime now) {
        if (r.isOverdue(now)) {
            return 0;
        }
        if (r.isHighPriorityPending()) {
            return 1;
        }
        if (r.getStatus().isPending()) {
            return 2;
        }
        return 3;
    }

    /**
     * Thứ tự sắp xếp: theo nhóm ưu tiên -> mức cấp bách thực tế (đã tính tăng do trễ hạn) giảm dần
     * -> hạn chót sớm trước -> mã tăng dần.
     * Riêng nhóm đã hoàn thành: hoàn thành gần nhất đứng trước.
     */
    public static Comparator<CustomerRequest> priorityComparator(final LocalDateTime now) {
        return new Comparator<CustomerRequest>() {
            @Override
            public int compare(CustomerRequest a, CustomerRequest b) {
                int ga = priorityGroup(a, now);
                int gb = priorityGroup(b, now);
                if (ga != gb) {
                    return Integer.compare(ga, gb);
                }
                if (ga == 3) {
                    LocalDateTime ca = a.getCompletedDate() == null ? a.getRequestDate() : a.getCompletedDate();
                    LocalDateTime cb = b.getCompletedDate() == null ? b.getRequestDate() : b.getCompletedDate();
                    int c = cb.compareTo(ca);
                    return c != 0 ? c : Integer.compare(a.getId(), b.getId());
                }
                int u = Integer.compare(b.getEffectiveUrgency(now).getLevel(), a.getEffectiveUrgency(now).getLevel());
                if (u != 0) {
                    return u;
                }
                int d = a.getDeadline().compareTo(b.getDeadline());
                if (d != 0) {
                    return d;
                }
                return Integer.compare(a.getId(), b.getId());
            }
        };
    }

    /** Danh sách yêu cầu quá hạn (chưa hoàn thành), đã sắp xếp. */
    public List<CustomerRequest> getOverdue() {
        LocalDateTime now = now();
        List<CustomerRequest> result = new ArrayList<CustomerRequest>();
        for (CustomerRequest r : getAllSorted()) {
            if (r.isOverdue(now)) {
                result.add(r);
            }
        }
        return result;
    }

    /** Danh sách yêu cầu tồn đọng có mức ưu tiên cao nhưng CHƯA quá hạn. */
    public List<CustomerRequest> getHighPriorityPending() {
        LocalDateTime now = now();
        List<CustomerRequest> result = new ArrayList<CustomerRequest>();
        for (CustomerRequest r : getAllSorted()) {
            if (!r.isOverdue(now) && r.isHighPriorityPending()) {
                result.add(r);
            }
        }
        return result;
    }

    /** Thống kê nhanh: [tổng, tồn đọng, quá hạn, ưu tiên cao, hoàn thành]. */
    public int[] statistics() {
        LocalDateTime now = now();
        int pending = 0, overdue = 0, high = 0, done = 0;
        for (CustomerRequest r : requests) {
            if (r.getStatus().isPending()) {
                pending++;
            } else {
                done++;
            }
            if (r.isOverdue(now)) {
                overdue++;
            } else if (r.isHighPriorityPending()) {
                high++;
            }
        }
        return new int[]{requests.size(), pending, overdue, high, done};
    }

    public int size() {
        return requests.size();
    }

    /**
     * Thêm bộ dữ liệu mẫu phục vụ demo (có cả yêu cầu đã quá hạn).
     * Hàm này tạo dữ liệu với ngày yêu cầu trong quá khứ nên bỏ qua bước kiểm tra
     * "hạn chót phải sau hiện tại"; mã vẫn được cấp tự động, không trùng.
     *
     * @return số yêu cầu đã thêm
     */
    public int addDemoData() throws StorageException {
        LocalDateTime now = now();
        Object[][] samples = {
                // tên KH, SĐT, nội dung, ngày yêu cầu, hạn chót, mức độ, trạng thái
                {"Nguyễn Văn An", "0901234567", "Máy in văn phòng không nhận lệnh in, cần kỹ thuật kiểm tra.",
                        now.minusDays(3), now.minusHours(5), Urgency.CAO, RequestStatus.DANG_XU_LY},
                {"Trần Thị Bình", "0912345678", "Yêu cầu đổi trả sản phẩm lỗi (đơn hàng #A1023).",
                        now.minusDays(2), now.minusDays(1), Urgency.TRUNG_BINH, RequestStatus.CHO_XU_LY},
                {"Công ty TNHH Minh Phát", "02838123456", "Hệ thống mạng nội bộ mất kết nối toàn bộ tầng 3.",
                        now.minusHours(2), now.plusHours(4), Urgency.KHAN_CAP, RequestStatus.CHO_XU_LY},
                {"Lê Hoàng Cường", "", "Tư vấn gói bảo hành mở rộng cho laptop.",
                        now.minusHours(1), now.plusDays(5), Urgency.THAP, RequestStatus.CHO_XU_LY},
                {"Phạm Thu Dung", "0987654321", "Cài đặt phần mềm kế toán cho 5 máy tính mới.",
                        now.minusDays(1), now.plusDays(2), Urgency.CAO, RequestStatus.CHO_XU_LY},
                {"Võ Minh Em", "0933111222", "Cập nhật thông tin hoá đơn VAT.",
                        now.minusDays(4), now.minusDays(2), Urgency.TRUNG_BINH, RequestStatus.HOAN_THANH},
        };
        for (Object[] s : samples) {
            RequestStatus status = (RequestStatus) s[6];
            LocalDateTime requested = (LocalDateTime) s[3];
            LocalDateTime completed = status == RequestStatus.HOAN_THANH ? requested.plusDays(1) : null;
            requests.add(new CustomerRequest(nextId++, requested, (String) s[0], (String) s[1], (String) s[2],
                    (LocalDateTime) s[4], (Urgency) s[5], status, completed));
        }
        persist();
        return samples.length;
    }
}

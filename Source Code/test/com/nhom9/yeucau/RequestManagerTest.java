package com.nhom9.yeucau;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.exception.ValidationException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.model.RequestStatus;
import com.nhom9.yeucau.model.Urgency;
import com.nhom9.yeucau.service.RequestManager;
import com.nhom9.yeucau.storage.RequestRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

/**
 * Bộ kiểm thử tự động cho phần nghiệp vụ và lưu trữ (không cần thư viện ngoài như JUnit).
 *
 * Chạy: java -cp bin com.nhom9.yeucau.RequestManagerTest
 * Mỗi test in ra [PASS] hoặc [FAIL]; mã thoát khác 0 nếu có test thất bại.
 * Dùng đồng hồ giả lập (MutableClock) để kiểm tra trường hợp quá hạn mà không phải chờ thật.
 */
public class RequestManagerTest {

    private static int passed = 0;
    private static int failed = 0;

    /** Đồng hồ có thể chỉnh thời gian, dùng để giả lập "thời gian trôi qua". */
    static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(LocalDateTime start) {
            this.instant = start.toInstant(ZoneOffset.UTC);
        }

        void advanceHours(long hours) {
            instant = instant.plusSeconds(hours * 3600);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant; }
    }

    private static final LocalDateTime START = LocalDateTime.of(2026, 10, 29, 9, 0);

    private Path tempFile;
    private MutableClock clock;
    private RequestManager manager;

    private void setUp() throws Exception {
        tempFile = Files.createTempDirectory("yc-test").resolve("requests.txt");
        clock = new MutableClock(START);
        manager = new RequestManager(new RequestRepository(tempFile), clock);
        manager.load();
    }

    private RequestManager reopen() throws StorageException {
        RequestManager m = new RequestManager(new RequestRepository(tempFile), clock);
        m.load();
        return m;
    }

    private CustomerRequest add(String name, int deadlineHours, Urgency u) throws Exception {
        return manager.addRequest(name, "0901234567", "Nội dung của " + name, START.plusHours(deadlineHours), u);
    }

    // =====================================================================
    //  Các test case (tên trùng với mã trong docs/TestCases.md)
    // =====================================================================

    void tc01_addValidRequest() throws Exception {
        CustomerRequest r = add("Nguyễn Văn An", 24, Urgency.CAO);
        check(r.getId() == 1, "mã đầu tiên = 1");
        check("YC0001".equals(r.getCode()), "mã hiển thị YC0001");
        check(r.getRequestDate().equals(START), "ngày yêu cầu tự gán = thời điểm nhập");
        check(r.getStatus() == RequestStatus.CHO_XU_LY, "trạng thái mặc định Chờ xử lý");
    }

    void tc02_idsAreUniqueAndNotReusedAfterDelete() throws Exception {
        add("A", 5, Urgency.THAP);
        add("B", 5, Urgency.THAP);
        CustomerRequest c = add("C", 5, Urgency.THAP);
        manager.deleteRequest(c.getId());
        CustomerRequest d = add("D", 5, Urgency.THAP);
        check(d.getId() == 4, "sau khi xoá mã 3, mã mới là 4 (không cấp lại 3), thực tế: " + d.getId());
        // Đóng và mở lại chương trình: mã vẫn không bị cấp lại
        manager.deleteRequest(d.getId());
        manager = reopen();
        CustomerRequest e = add("E", 5, Urgency.THAP);
        check(e.getId() == 5, "sau khi mở lại, mã mới là 5, thực tế: " + e.getId());
    }

    void tc03_persistAndReload() throws Exception {
        add("Trần Thị Bình", 10, Urgency.KHAN_CAP);
        manager.addRequest("Lê Cường", "", "Nội dung có ký tự | đặc biệt\nvà xuống dòng \\ gạch chéo",
                START.plusDays(2), Urgency.THAP);
        RequestManager m2 = reopen();
        check(m2.size() == 2, "đọc lại đủ 2 yêu cầu");
        CustomerRequest r2 = m2.findById(2);
        check(r2 != null && r2.getContent().equals("Nội dung có ký tự | đặc biệt\nvà xuống dòng \\ gạch chéo"),
                "nội dung chứa | \\n \\ được lưu và đọc lại nguyên vẹn");
        check(m2.findById(1).getUrgency() == Urgency.KHAN_CAP, "mức độ được lưu đúng");
        check(m2.findById(1).getDeadline().equals(START.plusHours(10)), "hạn chót được lưu đúng");
    }

    void tc04_rejectEmptyName() throws Exception {
        expectInvalid(() -> manager.addRequest("   ", "", "abc", START.plusDays(1), Urgency.THAP), "tên trống");
    }

    void tc05_rejectInvalidNameChars() throws Exception {
        expectInvalid(() -> manager.addRequest("Nguyen@#$", "", "abc", START.plusDays(1), Urgency.THAP),
                "tên có ký tự @#$");
        char[] longName = new char[101];
        Arrays.fill(longName, 'a');
        expectInvalid(() -> manager.addRequest(new String(longName), "", "abc", START.plusDays(1), Urgency.THAP),
                "tên dài 101 ký tự");
    }

    void tc06_phoneValidation() throws Exception {
        expectInvalid(() -> manager.addRequest("An", "09abc", "abc", START.plusDays(1), Urgency.THAP), "SĐT có chữ");
        expectInvalid(() -> manager.addRequest("An", "1234", "abc", START.plusDays(1), Urgency.THAP), "SĐT quá ngắn");
        CustomerRequest r = manager.addRequest("An", "+84 901 234 567", "abc", START.plusDays(1), Urgency.THAP);
        check("0901234567".equals(r.getPhone()), "SĐT +84 được chuẩn hoá thành 0901234567");
        CustomerRequest r2 = manager.addRequest("Bình", "", "abc", START.plusDays(1), Urgency.THAP);
        check(r2.getPhone().isEmpty(), "SĐT để trống được chấp nhận");
    }

    void tc07_rejectEmptyContent() throws Exception {
        expectInvalid(() -> manager.addRequest("An", "", "  \n ", START.plusDays(1), Urgency.THAP), "nội dung trống");
    }

    void tc08_rejectDeadlineNotInFuture() throws Exception {
        expectInvalid(() -> manager.addRequest("An", "", "abc", START.minusHours(1), Urgency.THAP), "hạn chót trong quá khứ");
        expectInvalid(() -> manager.addRequest("An", "", "abc", START, Urgency.THAP), "hạn chót = hiện tại");
        expectInvalid(() -> manager.addRequest("An", "", "abc", null, Urgency.THAP), "thiếu hạn chót");
        expectInvalid(() -> manager.addRequest("An", "", "abc", START.plusYears(6), Urgency.THAP), "hạn chót quá 5 năm");
        check(manager.size() == 0, "không yêu cầu nào được thêm khi dữ liệu sai");
        check(manager.getNextId() == 1, "mã tiếp theo không bị tăng khi thêm thất bại");
    }

    void tc09_overdueDetection() throws Exception {
        CustomerRequest r = add("An", 2, Urgency.THAP);
        check(!r.isOverdue(manager.now()), "chưa quá hạn lúc vừa tạo");
        clock.advanceHours(3);
        check(r.isOverdue(manager.now()), "quá hạn sau 3 giờ (hạn 2 giờ)");
        check(manager.getOverdue().size() == 1, "getOverdue trả về 1 yêu cầu");
        manager.changeStatus(r.getId(), RequestStatus.HOAN_THANH);
        check(!r.isOverdue(manager.now()), "đã hoàn thành thì không còn tính là quá hạn");
        check(manager.getOverdue().isEmpty(), "getOverdue rỗng sau khi hoàn thành");
    }

    void tc10_prioritySorting() throws Exception {
        CustomerRequest normal = add("Thường", 48, Urgency.THAP);          // tồn đọng thường
        CustomerRequest high = add("Cao", 48, Urgency.CAO);                // ưu tiên cao
        CustomerRequest overdueSoon = add("SắpTrễ", 1, Urgency.THAP);      // sẽ quá hạn
        CustomerRequest urgent = add("Khẩn", 72, Urgency.KHAN_CAP);        // khẩn cấp
        CustomerRequest done = add("Xong", 48, Urgency.KHAN_CAP);
        manager.changeStatus(done.getId(), RequestStatus.HOAN_THANH);
        clock.advanceHours(2);

        List<CustomerRequest> sorted = manager.getAllSorted();
        int[] expected = {overdueSoon.getId(), urgent.getId(), high.getId(), normal.getId(), done.getId()};
        int[] actual = new int[sorted.size()];
        for (int i = 0; i < sorted.size(); i++) {
            actual[i] = sorted.get(i).getId();
        }
        check(Arrays.equals(expected, actual), "thứ tự: quá hạn > khẩn cấp > cao > thường > hoàn thành; thực tế "
                + Arrays.toString(actual));
        check(manager.getHighPriorityPending().size() == 2, "có 2 yêu cầu ưu tiên cao tồn đọng (không tính đã xong)");
    }

    void tc16_urgencyEscalatesWhenOverdue() throws Exception {
        CustomerRequest r = add("An", 2, Urgency.TRUNG_BINH);
        CustomerRequest top = add("Bình", 2, Urgency.KHAN_CAP);
        check(Urgency.values().length == 5, "có 5 mức độ cấp bách");
        clock.advanceHours(3);
        check(r.getEffectiveUrgency(manager.now()) == Urgency.TRUNG_BINH, "trễ chưa đủ 1 ngày thì giữ nguyên mức");
        clock.advanceHours(24);
        check(r.getEffectiveUrgency(manager.now()) == Urgency.CAO, "trễ 1 ngày tăng 1 mức (Trung bình -> Cao)");
        check(r.urgencyLabel(manager.now()).equals("Cao (↑ từ Trung bình)"), "nhãn hiển thị kèm mức gốc");
        clock.advanceHours(24);
        check(r.getEffectiveUrgency(manager.now()) == Urgency.RAT_CAO, "trễ 2 ngày tăng 2 mức (-> Rất cao)");
        clock.advanceHours(24 * 10);
        check(r.getEffectiveUrgency(manager.now()) == Urgency.KHAN_CAP, "trễ nhiều ngày thì dừng ở mức tối đa Khẩn cấp");
        check(top.getEffectiveUrgency(manager.now()) == Urgency.KHAN_CAP, "đã là Khẩn cấp thì không vượt quá");
        check(r.getUrgency() == Urgency.TRUNG_BINH, "mức gốc không bị thay đổi");
        manager.changeStatus(r.getId(), RequestStatus.HOAN_THANH);
        check(r.getEffectiveUrgency(manager.now()) == Urgency.TRUNG_BINH, "hoàn thành thì không tăng mức nữa");
    }

    void tc11_updateAndStatus() throws Exception {
        CustomerRequest r = add("An", 5, Urgency.THAP);
        expectInvalid(() -> manager.updateRequest(r.getId(), "An", "", "abc", START.minusHours(1),
                Urgency.THAP, RequestStatus.CHO_XU_LY), "sửa hạn chót trước ngày yêu cầu");
        clock.advanceHours(10); // yêu cầu đã quá hạn
        manager.updateRequest(r.getId(), "An Nguyễn", "", "nội dung mới", START.plusHours(20),
                Urgency.CAO, RequestStatus.DANG_XU_LY);
        check(!r.isOverdue(manager.now()), "gia hạn yêu cầu đã quá hạn thành công");
        check(r.getCustomerName().equals("An Nguyễn") && r.getStatus() == RequestStatus.DANG_XU_LY, "thông tin được cập nhật");
        manager.changeStatus(r.getId(), RequestStatus.HOAN_THANH);
        check(r.getCompletedDate() != null, "hoàn thành thì ghi nhận thời điểm hoàn thành");
        manager.changeStatus(r.getId(), RequestStatus.CHO_XU_LY);
        check(r.getCompletedDate() == null, "mở lại yêu cầu thì xoá thời điểm hoàn thành");
        expectInvalid(() -> manager.deleteRequest(999), "xoá mã không tồn tại");
    }

    void tc12_searchAndFilter() throws Exception {
        add("Nguyễn Văn An", 5, Urgency.THAP);
        add("Trần Thị Bình", 5, Urgency.THAP);
        CustomerRequest c = add("Lê Văn Cường", 5, Urgency.THAP);
        manager.changeStatus(c.getId(), RequestStatus.HOAN_THANH);
        check(manager.search("văn", null).size() == 2, "tìm 'văn' (không phân biệt hoa thường) ra 2 kết quả");
        check(manager.search("YC0002", null).size() == 1, "tìm theo mã YC0002");
        check(manager.search("", RequestStatus.HOAN_THANH).size() == 1, "lọc trạng thái Hoàn thành ra 1");
        check(manager.search("xyz", null).isEmpty(), "từ khoá không khớp ra 0");
    }

    void tc13_corruptLinesSkipped() throws Exception {
        add("An", 5, Urgency.THAP);
        List<String> lines = new java.util.ArrayList<String>(Files.readAllLines(tempFile, StandardCharsets.UTF_8));
        lines.add("dòng rác không đúng định dạng");
        lines.add("abc|Tên|0901|nd|2026-10-29T09:00|2026-10-30T09:00|CAO|CHO_XU_LY|");      // mã không phải số
        lines.add("7|Tên|0901|nd|2026-10-29T09:00:00|2026-10-30T09:00:00|SIEU_CAP|CHO_XU_LY|"); // mức độ sai
        Files.write(tempFile, lines, StandardCharsets.UTF_8);
        RequestManager m2 = new RequestManager(new RequestRepository(tempFile), clock);
        int skipped = m2.load();
        check(skipped == 3, "bỏ qua 3 dòng lỗi, thực tế: " + skipped);
        check(m2.size() == 1, "vẫn đọc được 1 yêu cầu hợp lệ");
    }

    void tc14_saveFailureRollsBack() throws Exception {
        // Đặt file dữ liệu bên trong một "thư mục" thực chất là file -> ghi chắc chắn thất bại
        Path blocker = Files.createTempFile("yc-blocker", ".txt");
        RequestManager broken = new RequestManager(new RequestRepository(blocker.resolve("requests.txt")), clock);
        try {
            broken.addRequest("An", "", "abc", START.plusDays(1), Urgency.THAP);
            check(false, "phải ném StorageException");
        } catch (StorageException e) {
            check(broken.size() == 0, "lỗi ghi file -> hoàn tác, không thêm vào danh sách");
            check(broken.getNextId() == 1, "lỗi ghi file -> mã tiếp theo không tăng");
        }
    }

    void tc15_missingFileStartsEmpty() throws Exception {
        check(manager.size() == 0 && manager.getNextId() == 1, "lần chạy đầu (chưa có file) bắt đầu rỗng, mã = 1");
    }

    // =====================================================================
    //  Bộ chạy test đơn giản
    // =====================================================================

    interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void expectInvalid(ThrowingRunnable action, String what) throws Exception {
        try {
            action.run();
            check(false, "phải báo lỗi: " + what);
        } catch (ValidationException e) {
            check(true, "báo lỗi đúng (" + what + "): " + e.getMessage());
        }
    }

    private static void check(boolean condition, String message) {
        if (condition) {
            passed++;
            System.out.println("    ok   " + message);
        } else {
            failed++;
            System.out.println("    FAIL " + message);
        }
    }

    public static void main(String[] args) throws Exception {
        RequestManagerTest t = new RequestManagerTest();
        java.lang.reflect.Method[] methods = RequestManagerTest.class.getDeclaredMethods();
        Arrays.sort(methods, (a, b) -> a.getName().compareTo(b.getName()));
        int caseFailures = 0;
        for (java.lang.reflect.Method m : methods) {
            if (!m.getName().startsWith("tc")) {
                continue;
            }
            int before = failed;
            System.out.println(m.getName());
            try {
                t.setUp();
                m.invoke(t);
            } catch (java.lang.reflect.InvocationTargetException e) {
                failed++;
                System.out.println("    FAIL ngoại lệ không mong đợi: " + e.getCause());
            }
            boolean ok = failed == before;
            if (!ok) {
                caseFailures++;
            }
            System.out.println("  => " + (ok ? "[PASS]" : "[FAIL]"));
        }
        System.out.println();
        System.out.println("Tổng kết: " + passed + " kiểm tra đạt, " + failed + " kiểm tra lỗi, "
                + caseFailures + " test case thất bại.");
        if (failed > 0) {
            System.exit(1);
        }
    }
}

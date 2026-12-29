package com.nhom9.yeucau.storage;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.model.RequestStatus;
import com.nhom9.yeucau.model.Urgency;
import com.nhom9.yeucau.util.DateUtils;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đọc / ghi danh sách yêu cầu xuống ổ cứng (file văn bản UTF-8).
 *
 * Định dạng file:
 * <pre>
 * # NEXT_ID=6
 * 1|Nguyễn Văn A|0901234567|Nội dung...|2026-10-29T08:00:00|2026-10-30T17:00:00|CAO|CHO_XU_LY|
 * </pre>
 * - Dòng đầu lưu mã tiếp theo, để mã đã xoá KHÔNG bị cấp lại (đảm bảo không trùng).
 * - Các trường cách nhau bởi '|'. Ký tự '|', '\' và xuống dòng trong dữ liệu được escape.
 * - Ghi vào file tạm rồi đổi tên, tránh làm hỏng file nếu chương trình bị tắt giữa chừng.
 */
public class RequestRepository {

    private static final String NEXT_ID_PREFIX = "# NEXT_ID=";
    private static final String SEPARATOR = "|";
    private static final int FIELD_COUNT = 9;

    private final Path file;

    /** Số dòng bị lỗi (bỏ qua) ở lần đọc gần nhất, để GUI báo cho người dùng. */
    private int skippedLines;

    public RequestRepository(Path file) {
        this.file = file;
    }

    public Path getFile() {
        return file;
    }

    public int getSkippedLines() {
        return skippedLines;
    }

    /** Kết quả đọc file: danh sách yêu cầu và mã tiếp theo. */
    public static class LoadResult {
        public final List<CustomerRequest> requests;
        public final int nextId;

        LoadResult(List<CustomerRequest> requests, int nextId) {
            this.requests = requests;
            this.nextId = nextId;
        }
    }

    /**
     * Đọc toàn bộ dữ liệu. Nếu file chưa tồn tại (lần chạy đầu) thì trả về danh sách rỗng.
     * Dòng sai định dạng sẽ bị bỏ qua và được đếm vào skippedLines.
     */
    public LoadResult load() throws StorageException {
        skippedLines = 0;
        List<CustomerRequest> list = new ArrayList<CustomerRequest>();
        int nextId = 1;
        if (!Files.exists(file)) {
            return new LoadResult(list, nextId);
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                if (line.startsWith(NEXT_ID_PREFIX)) {
                    try {
                        nextId = Math.max(nextId, Integer.parseInt(line.substring(NEXT_ID_PREFIX.length()).trim()));
                    } catch (NumberFormatException e) {
                        skippedLines++;
                    }
                    continue;
                }
                if (line.startsWith("#")) {
                    continue; // dòng chú thích
                }
                try {
                    CustomerRequest r = parseLine(line);
                    list.add(r);
                    // Đảm bảo nextId luôn lớn hơn mọi mã đang có, kể cả khi dòng NEXT_ID bị sửa tay sai.
                    nextId = Math.max(nextId, r.getId() + 1);
                } catch (RuntimeException e) {
                    skippedLines++;
                }
            }
        } catch (IOException e) {
            throw new StorageException("Không đọc được file dữ liệu: " + file.toAbsolutePath(), e);
        }
        return new LoadResult(list, nextId);
    }

    /** Ghi toàn bộ danh sách xuống file (ghi file tạm rồi thay thế file cũ). */
    public void save(List<CustomerRequest> requests, int nextId) throws StorageException {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(NEXT_ID_PREFIX + nextId);
                writer.newLine();
                writer.write("# id|khach_hang|dien_thoai|noi_dung|ngay_yeu_cau|han_chot|muc_do|trang_thai|ngay_hoan_thanh");
                writer.newLine();
                for (CustomerRequest r : requests) {
                    writer.write(toLine(r));
                    writer.newLine();
                }
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new StorageException("Không ghi được file dữ liệu: " + file.toAbsolutePath(), e);
        }
    }

    /**
     * Sao lưu file hiện tại (dùng khi phát hiện dòng lỗi, để lần ghi sau không làm mất dữ liệu gốc).
     *
     * @return đường dẫn file sao lưu
     */
    public Path backup() throws StorageException {
        Path target = file.resolveSibling(file.getFileName() + ".bak");
        try {
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException e) {
            throw new StorageException("Không sao lưu được file dữ liệu", e);
        }
    }

    // ----- Chuyển đổi giữa đối tượng và một dòng văn bản -----

    private String toLine(CustomerRequest r) {
        String[] fields = {
                String.valueOf(r.getId()),
                escape(r.getCustomerName()),
                escape(r.getPhone()),
                escape(r.getContent()),
                r.getRequestDate().format(DateUtils.STORAGE),
                r.getDeadline().format(DateUtils.STORAGE),
                r.getUrgency().name(),
                r.getStatus().name(),
                r.getCompletedDate() == null ? "" : r.getCompletedDate().format(DateUtils.STORAGE)
        };
        return String.join(SEPARATOR, fields);
    }

    /** Phân tích một dòng; ném RuntimeException nếu sai định dạng. */
    private CustomerRequest parseLine(String line) {
        List<String> f = split(line);
        if (f.size() != FIELD_COUNT) {
            throw new IllegalArgumentException("Sai số trường: " + f.size());
        }
        int id = Integer.parseInt(f.get(0).trim());
        if (id <= 0) {
            throw new IllegalArgumentException("Mã không hợp lệ");
        }
        LocalDateTime requestDate = LocalDateTime.parse(f.get(4), DateUtils.STORAGE);
        LocalDateTime deadline = LocalDateTime.parse(f.get(5), DateUtils.STORAGE);
        Urgency urgency = Urgency.valueOf(f.get(6));
        RequestStatus status = RequestStatus.valueOf(f.get(7));
        LocalDateTime completed = f.get(8).isEmpty() ? null : LocalDateTime.parse(f.get(8), DateUtils.STORAGE);
        return new CustomerRequest(id, requestDate, f.get(1), f.get(2), f.get(3),
                deadline, urgency, status, completed);
    }

    /** Escape: '\' -> "\\", '|' -> "\p", xuống dòng -> "\n". */
    static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '|': sb.append("\\p"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': break; // bỏ ký tự CR của Windows
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Tách dòng theo '|' và đồng thời giải mã các ký tự đã escape. */
    static List<String> split(String line) {
        List<String> result = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char next = line.charAt(++i);
                switch (next) {
                    case 'p': cur.append('|'); break;
                    case 'n': cur.append('\n'); break;
                    default: cur.append(next);
                }
            } else if (c == '|') {
                result.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        result.add(cur.toString());
        return result;
    }
}

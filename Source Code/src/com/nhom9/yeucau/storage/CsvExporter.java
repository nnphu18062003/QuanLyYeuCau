package com.nhom9.yeucau.storage;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.util.DateUtils;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Xuất danh sách yêu cầu ra file CSV (mở được bằng Excel / Numbers).
 * Ghi kèm BOM UTF-8 để Excel hiển thị đúng tiếng Việt.
 */
public final class CsvExporter {

    private CsvExporter() {
    }

    public static void export(List<CustomerRequest> requests, Path file, LocalDateTime now) throws StorageException {
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write('﻿');
            w.write("Mã,Khách hàng,Điện thoại,Nội dung,Ngày yêu cầu,Hạn chót,Mức độ,Trạng thái,Quá hạn,Ngày hoàn thành");
            w.newLine();
            for (CustomerRequest r : requests) {
                w.write(String.join(",",
                        r.getCode(),
                        quote(r.getCustomerName()),
                        quote(r.getPhone()),
                        quote(r.getContent()),
                        DateUtils.format(r.getRequestDate()),
                        DateUtils.format(r.getDeadline()),
                        r.urgencyLabel(now),
                        r.getStatus().getLabel(),
                        r.isOverdue(now) ? "Có" : "Không",
                        DateUtils.format(r.getCompletedDate())));
                w.newLine();
            }
        } catch (IOException e) {
            throw new StorageException("Không xuất được file CSV: " + file.toAbsolutePath(), e);
        }
    }

    /** Bọc giá trị trong dấu nháy kép, nhân đôi dấu nháy bên trong (chuẩn CSV). */
    private static String quote(String s) {
        return "\"" + (s == null ? "" : s.replace("\"", "\"\"")) + "\"";
    }
}

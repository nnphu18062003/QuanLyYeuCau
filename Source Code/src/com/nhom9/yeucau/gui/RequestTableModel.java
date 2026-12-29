package com.nhom9.yeucau.gui;

import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.util.DateUtils;

import javax.swing.table.AbstractTableModel;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Mô hình dữ liệu cho JTable: mỗi dòng là một yêu cầu.
 * Thứ tự dòng giữ nguyên thứ tự ưu tiên do RequestManager sắp xếp.
 */
public class RequestTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS = {
            "Mã", "Khách hàng", "Điện thoại", "Nội dung yêu cầu", "Ngày yêu cầu",
            "Hạn chót", "Thời gian còn lại", "Mức độ", "Trạng thái", "Cảnh báo"
    };

    private List<CustomerRequest> data = new ArrayList<CustomerRequest>();
    private LocalDateTime now = LocalDateTime.now();

    public void setData(List<CustomerRequest> data, LocalDateTime now) {
        this.data = data;
        this.now = now;
        fireTableDataChanged();
    }

    public CustomerRequest getRequestAt(int row) {
        return row >= 0 && row < data.size() ? data.get(row) : null;
    }

    public LocalDateTime getNow() {
        return now;
    }

    @Override
    public int getRowCount() {
        return data.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int row, int col) {
        CustomerRequest r = data.get(row);
        switch (col) {
            case 0: return r.getCode();
            case 1: return r.getCustomerName();
            case 2: return r.getPhone();
            case 3: return r.getContent().replace('\n', ' ');
            case 4: return DateUtils.format(r.getRequestDate());
            case 5: return DateUtils.format(r.getDeadline());
            case 6: return r.getStatus().isPending() ? DateUtils.remaining(now, r.getDeadline()) : "-";
            case 7: return r.urgencyLabel(now);
            case 8: return r.getStatus().getLabel();
            case 9: return alertText(r);
            default: return "";
        }
    }

    private String alertText(CustomerRequest r) {
        if (r.isOverdue(now)) {
            return "QUÁ HẠN";
        }
        if (r.isHighPriorityPending()) {
            return "Ưu tiên cao";
        }
        return "";
    }
}

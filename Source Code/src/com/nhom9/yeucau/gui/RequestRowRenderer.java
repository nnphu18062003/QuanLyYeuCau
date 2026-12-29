package com.nhom9.yeucau.gui;

import com.nhom9.yeucau.model.CustomerRequest;

import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;

/**
 * Tô màu từng dòng của bảng theo tình trạng yêu cầu:
 * đỏ nhạt = quá hạn, cam nhạt = ưu tiên cao còn tồn đọng, xám = đã hoàn thành.
 */
public class RequestRowRenderer extends DefaultTableCellRenderer {
    private static final long serialVersionUID = 1L;

    static final Color OVERDUE = new Color(255, 205, 205);
    static final Color HIGH = new Color(255, 232, 190);
    static final Color DONE = new Color(232, 232, 232);
    private static final Color NORMAL = Color.WHITE;

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
        super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        RequestTableModel model = (RequestTableModel) table.getModel();
        CustomerRequest r = model.getRequestAt(table.convertRowIndexToModel(row));
        Font base = table.getFont();
        setFont(base);
        if (r == null) {
            return this;
        }
        if (!isSelected) {
            if (r.isOverdue(model.getNow())) {
                setBackground(OVERDUE);
            } else if (r.isHighPriorityPending()) {
                setBackground(HIGH);
            } else if (!r.getStatus().isPending()) {
                setBackground(DONE);
            } else {
                setBackground(NORMAL);
            }
            setForeground(r.getStatus().isPending() ? Color.BLACK : Color.GRAY);
        }
        // Cột cảnh báo in đậm, màu đỏ để nổi bật
        if (column == 9 && r.needsAlert(model.getNow())) {
            setFont(base.deriveFont(Font.BOLD));
            if (!isSelected) {
                setForeground(new Color(180, 0, 0));
            }
        }
        return this;
    }
}

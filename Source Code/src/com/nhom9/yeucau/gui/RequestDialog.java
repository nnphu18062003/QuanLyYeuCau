package com.nhom9.yeucau.gui;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.exception.ValidationException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.model.RequestStatus;
import com.nhom9.yeucau.model.Urgency;
import com.nhom9.yeucau.service.RequestManager;
import com.nhom9.yeucau.util.DateUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDateTime;
import java.util.Calendar;

/**
 * Hộp thoại nhập thông tin yêu cầu, dùng cho cả hai chế độ:
 * - Thêm mới (request == null): mã và ngày yêu cầu hiển thị "tự động", trạng thái mặc định Chờ xử lý.
 * - Chỉnh sửa (request != null): cho phép đổi thông tin và trạng thái.
 *
 * Hộp thoại chỉ đóng khi lưu thành công; nếu dữ liệu sai sẽ báo lỗi và giữ nguyên nội dung đã nhập.
 */
public class RequestDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    private final RequestManager manager;
    private final CustomerRequest editing;

    private final JTextField nameField = new JTextField(28);
    private final JTextField phoneField = new JTextField(28);
    private final JTextArea contentArea = new JTextArea(5, 28);
    private final JSpinner deadlineSpinner;
    private final JComboBox<Urgency> urgencyBox = new JComboBox<Urgency>(Urgency.values());
    private final JComboBox<RequestStatus> statusBox = new JComboBox<RequestStatus>(RequestStatus.values());

    private boolean saved = false;
    private CustomerRequest result;

    public RequestDialog(JFrame owner, RequestManager manager, CustomerRequest editing) {
        super(owner, editing == null ? "Thêm yêu cầu mới" : "Sửa yêu cầu " + editing.getCode(), true);
        this.manager = manager;
        this.editing = editing;

        // Spinner chọn ngày giờ hạn chót, mặc định = hiện tại + 1 ngày
        LocalDateTime initial = editing == null ? manager.now().plusDays(1) : editing.getDeadline();
        deadlineSpinner = new JSpinner(new SpinnerDateModel(DateUtils.toDate(initial), null, null, Calendar.MINUTE));
        JSpinner.DateEditor editor = new JSpinner.DateEditor(deadlineSpinner, "dd/MM/yyyy HH:mm");
        // Không cho phép ngày "tràn" như 32/13/2026 (mặc định Java sẽ tự đổi thành 01/02/2027)
        editor.getFormat().setLenient(false);
        deadlineSpinner.setEditor(editor);

        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        urgencyBox.setSelectedItem(Urgency.TRUNG_BINH);

        if (editing != null) {
            nameField.setText(editing.getCustomerName());
            phoneField.setText(editing.getPhone());
            contentArea.setText(editing.getContent());
            urgencyBox.setSelectedItem(editing.getUrgency());
            statusBox.setSelectedItem(editing.getStatus());
        }

        setContentPane(buildContent());
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private JPanel buildContent() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;

        String code = editing == null
                ? String.format("YC%04d (tự động)", manager.getNextId())
                : editing.getCode();
        String date = editing == null
                ? "Tự động gán khi lưu"
                : DateUtils.format(editing.getRequestDate());

        addRow(form, c, row++, "Mã yêu cầu:", readOnly(code));
        addRow(form, c, row++, "Ngày yêu cầu:", readOnly(date));
        addRow(form, c, row++, "Khách hàng (*):", nameField);
        addRow(form, c, row++, "Điện thoại:", phoneField);
        addRow(form, c, row++, "Nội dung (*):", new JScrollPane(contentArea));
        addRow(form, c, row++, "Hạn chót (*):", buildDeadlinePanel());
        addRow(form, c, row++, "Mức độ cấp bách:", urgencyBox);
        if (editing != null) {
            addRow(form, c, row++, "Trạng thái:", statusBox);
        }

        JLabel note = new JLabel("(*) bắt buộc. Định dạng hạn chót: ngày/tháng/năm giờ:phút");
        note.setFont(note.getFont().deriveFont(11f));
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 2;
        form.add(note, c);

        JButton saveBtn = new JButton("Lưu");
        JButton cancelBtn = new JButton("Huỷ");
        saveBtn.addActionListener(e -> onSave());
        cancelBtn.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(saveBtn);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(saveBtn);
        buttons.add(cancelBtn);

        JPanel root = new JPanel(new BorderLayout());
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        return root;
    }

    /** Spinner hạn chót kèm các nút chọn nhanh +1 giờ, +1 ngày, +3 ngày, +7 ngày. */
    private JPanel buildDeadlinePanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.add(deadlineSpinner);
        addQuickButton(p, "+1 giờ", 0, 1);
        addQuickButton(p, "+1 ngày", 1, 0);
        addQuickButton(p, "+3 ngày", 3, 0);
        addQuickButton(p, "+7 ngày", 7, 0);
        return p;
    }

    private void addQuickButton(JPanel p, String text, final int days, final int hours) {
        JButton b = new JButton(text);
        b.setMargin(new Insets(1, 4, 1, 4));
        b.setToolTipText("Đặt hạn chót = thời điểm hiện tại " + text);
        b.addActionListener(e -> deadlineSpinner.setValue(
                DateUtils.toDate(manager.now().plusDays(days).plusHours(hours))));
        p.add(b);
    }

    private static JTextField readOnly(String text) {
        JTextField f = new JTextField(text);
        f.setEditable(false);
        f.setFocusable(false);
        return f;
    }

    private static void addRow(JPanel form, GridBagConstraints c, int row, String label, java.awt.Component comp) {
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 1;
        c.weightx = 0;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        form.add(comp, c);
    }

    /** Gọi RequestManager để lưu; bắt lỗi và hiển thị thông báo thân thiện. */
    private void onSave() {
        try {
            // Đảm bảo giá trị đang gõ dở trong spinner được ghi nhận
            deadlineSpinner.commitEdit();
        } catch (java.text.ParseException e) {
            showError("Hạn chót không đúng định dạng dd/MM/yyyy HH:mm.");
            return;
        }
        LocalDateTime deadline = DateUtils.fromDate((java.util.Date) deadlineSpinner.getValue());
        try {
            if (editing == null) {
                result = manager.addRequest(nameField.getText(), phoneField.getText(), contentArea.getText(),
                        deadline, (Urgency) urgencyBox.getSelectedItem());
            } else {
                manager.updateRequest(editing.getId(), nameField.getText(), phoneField.getText(),
                        contentArea.getText(), deadline, (Urgency) urgencyBox.getSelectedItem(),
                        (RequestStatus) statusBox.getSelectedItem());
                result = editing;
            }
            saved = true;
            dispose();
        } catch (ValidationException e) {
            showError(e.getMessage());
        } catch (StorageException e) {
            JOptionPane.showMessageDialog(this, e.getMessage() + "\nChi tiết: " + e.getCause().getMessage(),
                    "Lỗi lưu dữ liệu", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Dữ liệu không hợp lệ", JOptionPane.WARNING_MESSAGE);
    }

    public boolean isSaved() {
        return saved;
    }

    public CustomerRequest getResult() {
        return result;
    }
}

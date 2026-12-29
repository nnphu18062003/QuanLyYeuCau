package com.nhom9.yeucau.gui;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.exception.ValidationException;
import com.nhom9.yeucau.model.CustomerRequest;
import com.nhom9.yeucau.model.RequestStatus;
import com.nhom9.yeucau.service.RequestManager;
import com.nhom9.yeucau.storage.CsvExporter;
import com.nhom9.yeucau.util.DateUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cửa sổ chính của chương trình.
 *
 * Bố cục:
 * - Trên cùng: thanh cảnh báo (đỏ) + thanh công cụ (thêm, sửa, xoá, đổi trạng thái, tìm kiếm, lọc).
 * - Giữa: bảng danh sách yêu cầu, đã sắp xếp ưu tiên (quá hạn / ưu tiên cao nằm trên cùng).
 * - Dưới: chi tiết yêu cầu đang chọn + thống kê + chú thích màu.
 *
 * Một Timer chạy mỗi 30 giây để cập nhật bảng và tự động thông báo khi có yêu cầu
 * mới bị quá hạn hoặc mới trở thành ưu tiên cao.
 */
public class MainFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int REFRESH_MS = 30_000;

    private final RequestManager manager;
    private final RequestTableModel tableModel = new RequestTableModel();
    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<Object> statusFilter = new JComboBox<Object>();
    private final JTextArea detailArea = new JTextArea(6, 40);
    private final JLabel statsLabel = new JLabel();
    private final JPanel alertBar = new JPanel(new BorderLayout());
    private final JLabel alertLabel = new JLabel();

    /** Các cảnh báo đã thông báo (dạng "id:loại") để không hiện popup lặp lại. */
    private final Set<String> notifiedAlerts = new HashSet<String>();
    private boolean alertDialogOpen = false;

    public MainFrame(RequestManager manager, Path dataFile) {
        super("Hệ thống quản lý và xử lý yêu cầu của khách hàng - Nhóm 9");
        this.manager = manager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setJMenuBar(buildMenuBar());
        setLayout(new BorderLayout());
        add(buildTop(), BorderLayout.NORTH);
        add(buildCenterAndBottom(dataFile), BorderLayout.CENTER);

        setMinimumSize(new Dimension(1000, 600));
        setSize(1250, 720);
        setLocationRelativeTo(null);

        refresh();
        // Cập nhật định kỳ: thời gian còn lại, quá hạn mới phát sinh...
        new Timer(REFRESH_MS, e -> {
            refresh();
            checkAlerts(false);
        }).start();
    }

    // =====================================================================
    //  Xây dựng giao diện
    // =====================================================================

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("Tệp");
        JMenuItem export = new JMenuItem("Xuất danh sách ra CSV...");
        export.addActionListener(e -> onExport());
        JMenuItem reload = new JMenuItem("Tải lại dữ liệu từ file");
        reload.addActionListener(e -> onReload());
        JMenuItem exit = new JMenuItem("Thoát");
        exit.addActionListener(e -> dispose());
        file.add(export);
        file.add(reload);
        file.addSeparator();
        file.add(exit);

        JMenu data = new JMenu("Dữ liệu");
        JMenuItem add = new JMenuItem("Thêm yêu cầu...");
        add.addActionListener(e -> onAdd());
        JMenuItem alerts = new JMenuItem("Xem cảnh báo");
        alerts.addActionListener(e -> showAlertDialog(true));
        JMenuItem demo = new JMenuItem("Thêm dữ liệu mẫu (demo)");
        demo.addActionListener(e -> onDemo());
        data.add(add);
        data.add(alerts);
        data.addSeparator();
        data.add(demo);

        JMenu help = new JMenu("Trợ giúp");
        JMenuItem guide = new JMenuItem("Hướng dẫn sử dụng");
        guide.addActionListener(e -> showGuide());
        help.add(guide);

        bar.add(file);
        bar.add(data);
        bar.add(help);
        return bar;
    }

    private JPanel buildTop() {
        // Thanh cảnh báo màu đỏ, ẩn khi không có cảnh báo
        alertBar.setBackground(new Color(200, 40, 40));
        alertBar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        alertLabel.setForeground(Color.WHITE);
        alertLabel.setFont(alertLabel.getFont().deriveFont(Font.BOLD, 13f));
        JButton viewAlerts = new JButton("Xem chi tiết");
        viewAlerts.addActionListener(e -> showAlertDialog(true));
        alertBar.add(alertLabel, BorderLayout.CENTER);
        alertBar.add(viewAlerts, BorderLayout.EAST);

        // Thanh công cụ
        JButton addBtn = new JButton("Thêm yêu cầu");
        JButton editBtn = new JButton("Sửa");
        JButton deleteBtn = new JButton("Xoá");
        JButton processingBtn = new JButton("Đang xử lý");
        JButton doneBtn = new JButton("Hoàn thành");
        addBtn.addActionListener(e -> onAdd());
        editBtn.addActionListener(e -> onEdit());
        deleteBtn.addActionListener(e -> onDelete());
        processingBtn.addActionListener(e -> onChangeStatus(RequestStatus.DANG_XU_LY));
        doneBtn.addActionListener(e -> onChangeStatus(RequestStatus.HOAN_THANH));

        statusFilter.addItem("Tất cả");
        for (RequestStatus s : RequestStatus.values()) {
            statusFilter.addItem(s);
        }
        statusFilter.addActionListener(e -> refresh());
        searchField.setToolTipText("Tìm theo mã, tên khách hàng, số điện thoại hoặc nội dung");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
            public void changedUpdate(DocumentEvent e) { refresh(); }
        });

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        tools.add(addBtn);
        tools.add(editBtn);
        tools.add(deleteBtn);
        tools.add(new JLabel("  |  Đổi trạng thái:"));
        tools.add(processingBtn);
        tools.add(doneBtn);
        tools.add(new JLabel("  |  Tìm kiếm:"));
        tools.add(searchField);
        tools.add(new JLabel("Trạng thái:"));
        tools.add(statusFilter);

        JPanel top = new JPanel(new BorderLayout());
        top.add(alertBar, BorderLayout.NORTH);
        top.add(tools, BorderLayout.SOUTH);
        return top;
    }

    private JSplitPane buildCenterAndBottom(Path dataFile) {
        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new RequestRowRenderer());
        table.getTableHeader().setReorderingAllowed(false);
        int[] widths = {60, 160, 95, 260, 115, 115, 120, 80, 90, 90};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showDetail();
            }
        });
        // Nhấp đúp vào dòng để sửa
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    onEdit();
                }
            }
        });

        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

        JPanel bottom = new JPanel(new BorderLayout(4, 4));
        bottom.setBorder(BorderFactory.createTitledBorder("Chi tiết yêu cầu đang chọn"));
        bottom.add(new JScrollPane(detailArea), BorderLayout.CENTER);

        JPanel status = new JPanel(new BorderLayout());
        status.add(statsLabel, BorderLayout.WEST);
        status.add(buildLegend(), BorderLayout.EAST);
        JLabel fileLabel = new JLabel("File dữ liệu: " + dataFile.toAbsolutePath());
        fileLabel.setFont(fileLabel.getFont().deriveFont(11f));
        status.add(fileLabel, BorderLayout.SOUTH);
        bottom.add(status, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), bottom);
        split.setResizeWeight(0.72);
        return split;
    }

    private JPanel buildLegend() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        legend.add(colorBox(RequestRowRenderer.OVERDUE, "Quá hạn"));
        legend.add(colorBox(RequestRowRenderer.HIGH, "Ưu tiên cao"));
        legend.add(colorBox(RequestRowRenderer.DONE, "Hoàn thành"));
        return legend;
    }

    private static JLabel colorBox(Color color, String text) {
        JLabel l = new JLabel("  " + text + "  ");
        l.setOpaque(true);
        l.setBackground(color);
        l.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        return l;
    }

    // =====================================================================
    //  Cập nhật hiển thị
    // =====================================================================

    /** Nạp lại bảng theo từ khoá + bộ lọc, giữ nguyên dòng đang chọn nếu còn. */
    public void refresh() {
        CustomerRequest selected = getSelected();
        Object f = statusFilter.getSelectedItem();
        RequestStatus filter = f instanceof RequestStatus ? (RequestStatus) f : null;
        List<CustomerRequest> list = manager.search(searchField.getText(), filter);
        tableModel.setData(list, manager.now());
        if (selected != null) {
            selectById(selected.getId());
        }
        updateStats();
        updateAlertBar();
        showDetail();
    }

    private void updateStats() {
        int[] s = manager.statistics();
        statsLabel.setText(String.format(
                "Tổng: %d   |   Tồn đọng: %d   |   Quá hạn: %d   |   Ưu tiên cao: %d   |   Hoàn thành: %d   |   Đang hiển thị: %d",
                s[0], s[1], s[2], s[3], s[4], tableModel.getRowCount()));
    }

    private void updateAlertBar() {
        int overdue = manager.getOverdue().size();
        int high = manager.getHighPriorityPending().size();
        if (overdue + high == 0) {
            alertBar.setVisible(false);
            return;
        }
        alertLabel.setText("CẢNH BÁO: " + overdue + " yêu cầu đã QUÁ HẠN, "
                + high + " yêu cầu ƯU TIÊN CAO đang tồn đọng. Các yêu cầu này được xếp ở đầu danh sách.");
        alertBar.setVisible(true);
    }

    private void showDetail() {
        CustomerRequest r = getSelected();
        if (r == null) {
            detailArea.setText("Chọn một yêu cầu trong bảng để xem chi tiết. Nhấp đúp để sửa.");
            return;
        }
        LocalDateTime now = manager.now();
        StringBuilder sb = new StringBuilder();
        sb.append("Mã yêu cầu: ").append(r.getCode()).append('\n');
        sb.append("Khách hàng: ").append(r.getCustomerName());
        if (!r.getPhone().isEmpty()) {
            sb.append("   (ĐT: ").append(r.getPhone()).append(')');
        }
        sb.append('\n');
        sb.append("Ngày yêu cầu: ").append(DateUtils.format(r.getRequestDate()))
          .append("      |   Hạn chót: ").append(DateUtils.format(r.getDeadline()));
        if (r.getStatus().isPending()) {
            sb.append("  (").append(DateUtils.remaining(now, r.getDeadline())).append(')');
        }
        sb.append('\n');
        sb.append("Mức độ cấp bách: ").append(r.urgencyLabel(now)).append("      |   Trạng thái: ").append(r.getStatus());
        if (r.getCompletedDate() != null) {
            sb.append(" lúc ").append(DateUtils.format(r.getCompletedDate()));
        }
        sb.append('\n');
        sb.append("Nội dung: ").append(r.getContent());
        detailArea.setText(sb.toString());
        detailArea.setCaretPosition(0);
    }

    private CustomerRequest getSelected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : tableModel.getRequestAt(table.convertRowIndexToModel(row));
    }

    private void selectById(int id) {
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            if (tableModel.getRequestAt(i).getId() == id) {
                table.setRowSelectionInterval(i, i);
                table.scrollRectToVisible(table.getCellRect(i, 0, true));
                return;
            }
        }
    }

    // =====================================================================
    //  Cảnh báo tự động
    // =====================================================================

    /**
     * Kiểm tra cảnh báo. Popup chỉ hiện khi có cảnh báo MỚI (chưa thông báo lần nào),
     * hoặc khi force = true (người dùng bấm "Xem chi tiết").
     */
    public void checkAlerts(boolean force) {
        boolean hasNew = false;
        for (CustomerRequest r : manager.getOverdue()) {
            hasNew |= notifiedAlerts.add(r.getId() + ":overdue");
        }
        for (CustomerRequest r : manager.getHighPriorityPending()) {
            hasNew |= notifiedAlerts.add(r.getId() + ":high");
        }
        if (hasNew || force) {
            showAlertDialog(force);
        }
    }

    private void showAlertDialog(boolean force) {
        if (alertDialogOpen) {
            return;
        }
        List<CustomerRequest> overdue = manager.getOverdue();
        List<CustomerRequest> high = manager.getHighPriorityPending();
        if (overdue.isEmpty() && high.isEmpty()) {
            if (force) {
                JOptionPane.showMessageDialog(this, "Hiện không có yêu cầu nào quá hạn hoặc ưu tiên cao.",
                        "Cảnh báo", JOptionPane.INFORMATION_MESSAGE);
            }
            return;
        }
        LocalDateTime now = manager.now();
        StringBuilder sb = new StringBuilder();
        if (!overdue.isEmpty()) {
            sb.append("YÊU CẦU QUÁ HẠN (").append(overdue.size()).append("):\n");
            for (CustomerRequest r : overdue) {
                sb.append("  • ").append(r.getCode()).append(" - ").append(r.getCustomerName())
                  .append(" - ").append(r.urgencyLabel(now))
                  .append(" - hạn ").append(DateUtils.format(r.getDeadline()))
                  .append(" (").append(DateUtils.remaining(now, r.getDeadline())).append(")\n");
            }
            sb.append('\n');
        }
        if (!high.isEmpty()) {
            sb.append("YÊU CẦU ƯU TIÊN CAO ĐANG TỒN ĐỌNG (").append(high.size()).append("):\n");
            for (CustomerRequest r : high) {
                sb.append("  • ").append(r.getCode()).append(" - ").append(r.getCustomerName())
                  .append(" - ").append(r.urgencyLabel(now))
                  .append(" - hạn ").append(DateUtils.format(r.getDeadline()))
                  .append(" (").append(DateUtils.remaining(now, r.getDeadline())).append(")\n");
            }
        }
        JTextArea area = new JTextArea(sb.toString().trim());
        area.setEditable(false);
        area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(760, Math.min(360, 60 + 20 * (overdue.size() + high.size() + 3))));
        alertDialogOpen = true;
        try {
            JOptionPane.showMessageDialog(this, scroll, "Thông báo: yêu cầu cần xử lý gấp",
                    JOptionPane.WARNING_MESSAGE);
        } finally {
            alertDialogOpen = false;
        }
    }

    // =====================================================================
    //  Xử lý sự kiện
    // =====================================================================

    private void onAdd() {
        RequestDialog dialog = new RequestDialog(this, manager, null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            searchField.setText("");
            statusFilter.setSelectedIndex(0);
            refresh();
            selectById(dialog.getResult().getId());
            checkAlerts(false);
        }
    }

    private void onEdit() {
        CustomerRequest r = requireSelection();
        if (r == null) {
            return;
        }
        RequestDialog dialog = new RequestDialog(this, manager, r);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            refresh();
            checkAlerts(false);
        }
    }

    private void onDelete() {
        CustomerRequest r = requireSelection();
        if (r == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Bạn có chắc muốn xoá yêu cầu " + r.getCode() + " của khách hàng " + r.getCustomerName() + "?",
                "Xác nhận xoá", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            manager.deleteRequest(r.getId());
            refresh();
        } catch (ValidationException ex) {
            showWarning(ex.getMessage());
        } catch (StorageException ex) {
            showStorageError(ex);
        }
    }

    private void onChangeStatus(RequestStatus status) {
        CustomerRequest r = requireSelection();
        if (r == null) {
            return;
        }
        if (r.getStatus() == status) {
            showWarning("Yêu cầu " + r.getCode() + " đã ở trạng thái \"" + status + "\".");
            return;
        }
        try {
            manager.changeStatus(r.getId(), status);
            refresh();
        } catch (ValidationException ex) {
            showWarning(ex.getMessage());
        } catch (StorageException ex) {
            showStorageError(ex);
        }
    }

    private void onExport() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Xuất danh sách yêu cầu");
        chooser.setFileFilter(new FileNameExtensionFilter("File CSV (*.csv)", "csv"));
        chooser.setSelectedFile(new File("danh_sach_yeu_cau.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File f = chooser.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".csv")) {
            f = new File(f.getParentFile(), f.getName() + ".csv");
        }
        if (f.exists() && JOptionPane.showConfirmDialog(this, "File đã tồn tại. Ghi đè?", "Xác nhận",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            CsvExporter.export(manager.getAllSorted(), f.toPath(), manager.now());
            JOptionPane.showMessageDialog(this, "Đã xuất " + manager.size() + " yêu cầu ra:\n" + f.getAbsolutePath());
        } catch (StorageException ex) {
            showStorageError(ex);
        }
    }

    private void onReload() {
        try {
            int skipped = manager.load();
            notifiedAlerts.clear();
            refresh();
            if (skipped > 0) {
                showWarning("Đã bỏ qua " + skipped + " dòng dữ liệu bị lỗi định dạng.");
            }
            checkAlerts(false);
        } catch (StorageException ex) {
            showStorageError(ex);
        }
    }

    private void onDemo() {
        int answer = JOptionPane.showConfirmDialog(this,
                "Thêm 6 yêu cầu mẫu (gồm cả yêu cầu quá hạn) để chạy thử chương trình?",
                "Dữ liệu mẫu", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            manager.addDemoData();
            refresh();
            checkAlerts(false);
        } catch (StorageException ex) {
            showStorageError(ex);
        }
    }

    private void showGuide() {
        String text = "HƯỚNG DẪN SỬ DỤNG\n\n"
                + "1. Bấm \"Thêm yêu cầu\" để nhập yêu cầu mới. Mã (YCxxxx) và ngày yêu cầu được gán tự động.\n"
                + "2. Chọn một dòng rồi bấm \"Sửa\" (hoặc nhấp đúp) để chỉnh sửa, \"Xoá\" để xoá.\n"
                + "3. Bấm \"Đang xử lý\" / \"Hoàn thành\" để cập nhật nhanh trạng thái.\n"
                + "4. Ô Tìm kiếm lọc theo mã, tên, số điện thoại, nội dung; hộp Trạng thái lọc theo trạng thái.\n"
                + "5. Yêu cầu quá hạn (đỏ) và ưu tiên cao còn tồn đọng (cam) luôn nằm đầu danh sách;\n"
                + "   chương trình tự hiện thông báo khi có yêu cầu mới bị quá hạn (kiểm tra mỗi 30 giây).\n"
                + "6. Dữ liệu tự động lưu vào file sau mỗi thao tác. Menu Tệp > Xuất CSV để xuất ra Excel.\n"
                + "7. Menu Dữ liệu > Thêm dữ liệu mẫu để chạy thử nhanh.";
        JOptionPane.showMessageDialog(this, text, "Hướng dẫn", JOptionPane.INFORMATION_MESSAGE);
    }

    private CustomerRequest requireSelection() {
        CustomerRequest r = getSelected();
        if (r == null) {
            showWarning("Vui lòng chọn một yêu cầu trong bảng trước.");
        }
        return r;
    }

    private void showWarning(String message) {
        JOptionPane.showMessageDialog(this, message, "Thông báo", JOptionPane.WARNING_MESSAGE);
    }

    private void showStorageError(StorageException ex) {
        String cause = ex.getCause() == null ? "" : "\nChi tiết: " + ex.getCause().getMessage();
        JOptionPane.showMessageDialog(this, ex.getMessage() + cause, "Lỗi đọc/ghi file", JOptionPane.ERROR_MESSAGE);
    }

    /** Gọi sau khi cửa sổ hiển thị để thông báo các cảnh báo hiện có lúc khởi động. */
    public void startupAlerts() {
        SwingUtilities.invokeLater(() -> checkAlerts(false));
    }
}

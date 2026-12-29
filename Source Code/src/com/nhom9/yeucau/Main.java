package com.nhom9.yeucau;

import com.nhom9.yeucau.exception.StorageException;
import com.nhom9.yeucau.gui.MainFrame;
import com.nhom9.yeucau.service.RequestManager;
import com.nhom9.yeucau.storage.RequestRepository;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Điểm khởi chạy chương trình "Hệ thống quản lý và xử lý yêu cầu của khách hàng".
 *
 * Cách chạy: java -cp bin com.nhom9.yeucau.Main [đường_dẫn_file_dữ_liệu]
 * Mặc định dữ liệu lưu tại ~/YeuCauKhachHang/requests.txt (dùng chung cho mọi cách chạy).
 */
public class Main {

    public static void main(String[] args) {
        final Path dataFile = args.length > 0 ? Paths.get(args[0]) : defaultDataFile();

        SwingUtilities.invokeLater(() -> {
            setLookAndFeel();
            RequestRepository repository = new RequestRepository(dataFile);
            RequestManager manager = new RequestManager(repository);
            try {
                int skipped = manager.load();
                if (skipped > 0) {
                    // Sao lưu file gốc trước khi chương trình ghi đè (các dòng lỗi sẽ không được ghi lại)
                    String backup;
                    try {
                        backup = repository.backup().toAbsolutePath().toString();
                    } catch (StorageException e) {
                        backup = "(không sao lưu được: " + e.getCause().getMessage() + ")";
                    }
                    JOptionPane.showMessageDialog(null,
                            "File dữ liệu có " + skipped + " dòng bị lỗi định dạng và đã được bỏ qua.\n"
                                    + "Bản sao lưu file gốc: " + backup,
                            "Cảnh báo dữ liệu", JOptionPane.WARNING_MESSAGE);
                }
            } catch (StorageException e) {
                JOptionPane.showMessageDialog(null,
                        e.getMessage() + "\nChi tiết: " + e.getCause().getMessage()
                                + "\n\nChương trình sẽ thoát để tránh ghi đè mất dữ liệu.",
                        "Lỗi đọc dữ liệu", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
                return;
            }
            MainFrame frame = new MainFrame(manager, dataFile);
            frame.setVisible(true);
            frame.startupAlerts();
        });
    }

    /**
     * Mọi cách chạy (run.sh, VS Code, bấm đúp .jar, .app / .exe) đều dùng CHUNG một file:
     * ~/YeuCauKhachHang/requests.txt. Không phụ thuộc thư mục đang chạy, nên mở app bằng cách nào
     * cũng thấy cùng dữ liệu (bấm đúp .jar trên macOS có thư mục chạy là "/" nên không ghi được).
     * Lần đầu: nếu đã có file cũ data/requests.txt trong thư mục chạy thì chép sang để không mất dữ liệu.
     */
    private static Path defaultDataFile() {
        Path file = Paths.get(System.getProperty("user.home"), "YeuCauKhachHang", "requests.txt");
        Path legacy = Paths.get("data", "requests.txt");
        if (!Files.exists(file) && Files.isRegularFile(legacy)) {
            try {
                Files.createDirectories(file.getParent());
                Files.copy(legacy, file);
            } catch (IOException ignored) {
                // Không chép được thì bắt đầu với file mới
            }
        }
        return file;
    }

    /** Dùng giao diện Nimbus (hiển thị giống nhau trên Windows / macOS / Linux). */
    private static void setLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
        } catch (Exception ignored) {
            // Không đặt được thì dùng giao diện mặc định của Java
        }
    }
}

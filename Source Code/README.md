# Hệ thống quản lý và xử lý yêu cầu của khách hàng – Nhóm 9

Ứng dụng Java Swing quản lý yêu cầu khách hàng: mã tự tăng không trùng, tự gán ngày giờ, cảnh báo tự động yêu cầu quá hạn / ưu tiên cao (xếp lên đầu), lưu dữ liệu ra file.

## Chạy nhanh
- **VS Code**: File → Open Folder → chọn thư mục này → mở `src/com/nhom9/yeucau/Main.java` → **Run**.
  (Cần JDK 8+ và extension *Extension Pack for Java*.)
- **Terminal**: `./run.sh` (macOS/Linux) hoặc `run.bat` (Windows). Thêm tham số `test` để chạy kiểm thử.

## Đóng gói thành ứng dụng (kèm sẵn Java, máy chạy không cần cài JDK)
- **macOS**: `./build-app.sh` → `dist/QuanLyYeuCau.app`
- **Windows**: chạy `build-exe.bat` trên máy Windows → `dist\QuanLyYeuCau\QuanLyYeuCau.exe`
  (copy cả thư mục `dist\QuanLyYeuCau`, không copy riêng file .exe)
- Cả hai đều tạo thêm `dist/QuanLyYeuCau.jar`: chạy được trên mọi máy đã cài Java bằng `java -jar QuanLyYeuCau.jar`.

Mọi cách chạy (`run.sh`, VS Code, `.jar`, `.app`/`.exe`) đều dùng chung file dữ liệu `~/YeuCauKhachHang/requests.txt` (Windows: `C:\Users\<tên>\YeuCauKhachHang\requests.txt`).

Dữ liệu được lưu tại `~/YeuCauKhachHang/requests.txt` (tự tạo khi thêm yêu cầu đầu tiên), dùng chung cho mọi cách chạy.

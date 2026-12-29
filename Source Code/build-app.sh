#!/bin/sh
# Đóng gói chương trình thành ứng dụng macOS (kèm sẵn Java, không cần cài JDK để chạy).
#   ./build-app.sh       -> dist/QuanLyYeuCau.app  và  dist/QuanLyYeuCau.jar
# Cần JDK 14+ (có lệnh jpackage).
cd "$(dirname "$0")" || exit 1
rm -rf bin build dist
mkdir -p build dist
javac -encoding UTF-8 -d bin $(find src -name "*.java") || exit 1
jar --create --file dist/QuanLyYeuCau.jar --main-class com.nhom9.yeucau.Main -C bin . || exit 1
cp dist/QuanLyYeuCau.jar build/
jpackage --type app-image \
    --name QuanLyYeuCau \
    --app-version 1.0 \
    --vendor "Nhom 9" \
    --input build \
    --main-jar QuanLyYeuCau.jar \
    --main-class com.nhom9.yeucau.Main \
    --java-options "-Dfile.encoding=UTF-8 -Dyeucau.packaged=true" \
    --dest dist || exit 1
rm -rf build
echo "Xong: dist/QuanLyYeuCau.app (mở bằng: open dist/QuanLyYeuCau.app)"

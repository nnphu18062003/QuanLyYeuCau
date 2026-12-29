#!/bin/sh
# Biên dịch và chạy chương trình (macOS / Linux). Cách dùng:
#   ./run.sh         -> chạy giao diện
#   ./run.sh test    -> chạy bộ kiểm thử tự động
cd "$(dirname "$0")" || exit 1
rm -rf bin
javac -encoding UTF-8 -d bin $(find src test -name "*.java") || exit 1
if [ "$1" = "test" ]; then
    java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp bin com.nhom9.yeucau.RequestManagerTest
else
    java -Dfile.encoding=UTF-8 -cp bin com.nhom9.yeucau.Main
fi

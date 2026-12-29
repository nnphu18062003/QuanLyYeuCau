@echo off
REM Dong goi chuong trinh thanh ung dung Windows (kem san Java, khong can cai JDK de chay).
REM   build-exe.bat   ->  dist\QuanLyYeuCau\QuanLyYeuCau.exe
REM Can JDK 14+ (co lenh jpackage). Chay tren may Windows.
cd /d "%~dp0"
if exist bin rmdir /s /q bin
if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir build dist
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d bin @sources.txt || exit /b 1
del sources.txt
jar --create --file dist\QuanLyYeuCau.jar --main-class com.nhom9.yeucau.Main -C bin . || exit /b 1
copy dist\QuanLyYeuCau.jar build\ > nul
jpackage --type app-image ^
    --name QuanLyYeuCau ^
    --app-version 1.0 ^
    --vendor "Nhom 9" ^
    --input build ^
    --main-jar QuanLyYeuCau.jar ^
    --main-class com.nhom9.yeucau.Main ^
    --java-options "-Dfile.encoding=UTF-8 -Dyeucau.packaged=true" ^
    --dest dist || exit /b 1
rmdir /s /q build
echo Xong: dist\QuanLyYeuCau\QuanLyYeuCau.exe

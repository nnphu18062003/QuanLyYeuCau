@echo off
REM Bien dich va chay chuong trinh (Windows). Dung: run.bat  hoac  run.bat test
cd /d "%~dp0"
if exist bin rmdir /s /q bin
dir /s /b src\*.java test\*.java > sources.txt
javac -encoding UTF-8 -d bin @sources.txt || exit /b 1
del sources.txt
if "%1"=="test" (
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp bin com.nhom9.yeucau.RequestManagerTest
) else (
  java -Dfile.encoding=UTF-8 -cp bin com.nhom9.yeucau.Main
)

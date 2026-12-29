@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (echo BUILD FAILED) else (echo DONE: build\libs\snowmanmod-1.0.0.jar)
pause

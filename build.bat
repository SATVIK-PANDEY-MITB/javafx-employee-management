@echo off
REM Builds, tests and starts the Employee Management System on Windows.
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
    echo Java was not found. Install JDK 11 or newer, for example from https://adoptium.net
    exit /b 1
)

call "%~dp0mvnw.cmd" clean package
if errorlevel 1 exit /b 1

java -jar target\EmployeeManagementSystem-1.0.0.jar

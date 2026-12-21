@echo off
echo ========================================
echo Krietiva WebSocket Backend Starter
echo ========================================
echo.

cd /d "%~dp0"

echo [1/3] Checking if Maven is installed...
where mvn >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Maven is not installed or not in PATH
    echo Please install Maven from: https://maven.apache.org/download.cgi
    pause
    exit /b 1
)
echo Maven found!
echo.

echo [2/3] Building the project...
call mvn clean install -DskipTests
if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Build failed
    pause
    exit /b 1
)
echo Build successful!
echo.

echo [3/3] Starting the backend server...
echo Backend will be available at: http://localhost:8080
echo WebSocket endpoint: ws://localhost:8080/ws
echo.
echo Press Ctrl+C to stop the server
echo.

call mvn spring-boot:run

pause

@echo off
setlocal
cd /d "%~dp0"
call mvn clean package
if errorlevel 1 (
    echo.
    echo Build failed.
    pause
    exit /b 1
)
echo.
echo Build complete:
echo %CD%\sentinel-launcher\target\Sentinel.jar
pause
endlocal

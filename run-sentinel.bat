@echo off
setlocal
cd /d "%~dp0"
java -jar sentinel-launcher\target\Sentinel.jar
if errorlevel 1 (
    echo.
    echo Sentinel exited with an error.
    pause
)
endlocal

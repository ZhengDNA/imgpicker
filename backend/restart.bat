@echo off
setlocal enabledelayedexpansion

REM ---- Configuration ----
if not defined JAVA_BIN set JAVA_BIN=java

REM Find JAR in current directory
set JAR_FILE=
for %%f in (imgpicker-backend-*.jar) do (
    if not defined JAR_FILE set JAR_FILE=%%f
)
if not defined JAR_FILE (
    echo [ERROR] No JAR file found in current directory.
    echo        Place imgpicker-backend-*.jar here.
    exit /b 1
)

echo =========================================
echo   ImagePicker Restart
echo   %DATE% %TIME%
echo   Java: %JAVA_BIN%
echo   JAR:  %JAR_FILE%
echo =========================================

REM ---- Stop existing process ----
if exist "app.pid" (
    set /p PID=<app.pid
    echo [STOP] Found PID: !PID!
    taskkill /PID !PID! /F 2>nul
    if !ERRORLEVEL! EQU 0 (
        echo [STOP] Process stopped.
    ) else (
        echo [STOP] Process not running.
    )
    del app.pid 2>nul
) else (
    echo [STOP] No PID file found.
)

timeout /t 2 /nobreak >nul

REM ---- Start ----
echo [START] Launching...
if not exist "logs" mkdir logs

start /B "" "%JAVA_BIN%" -jar "%JAR_FILE%" ^
    > logs\stdout.log 2> logs\stderr.log

echo [START] Application launched.
echo.
echo Logs: logs\imgpicker.log
echo =========================================

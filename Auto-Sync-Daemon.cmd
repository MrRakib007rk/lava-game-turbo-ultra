@echo off
title Lava Gaming Dashboard - Continuous Google Drive Auto-Sync Daemon
cd /d "%~dp0"
echo Starting Lava Gaming Dashboard auto-sync watcher...
set "PYTHON_EXE=%USERPROFILE%\AppData\Local\Python\bin\python.exe"
if not exist "%PYTHON_EXE%" set "PYTHON_EXE=python"
"%PYTHON_EXE%" -B watch_and_sync.py %*
if errorlevel 1 echo Drive sync exited with an error.
pause

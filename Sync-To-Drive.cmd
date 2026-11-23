@echo off
title Lava Gaming Dashboard - Sync to Google Drive
cd /d "%~dp0"
set "PYTHON_EXE=%USERPROFILE%\AppData\Local\Python\bin\python.exe"
if not exist "%PYTHON_EXE%" set "PYTHON_EXE=python"
"%PYTHON_EXE%" -B sync_to_drive.py %*
if errorlevel 1 echo Drive sync exited with an error.
echo.
pause

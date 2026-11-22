@echo off
title Lava Gaming Dashboard - Continuous Google Drive Auto-Sync Daemon
cd /d "%~dp0"
echo Starting Lava Gaming Dashboard auto-sync watcher...
python watch_and_sync.py
pause

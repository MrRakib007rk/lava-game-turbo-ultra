@echo off
setlocal
set "adb=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
"%adb%" -d shell "unzip -p $(pm path com.rk.lavadashboard | head -1 | cut -c9-) assets/start_lava_daemon.sh > /data/local/tmp/rk-start-collector.sh && test -s /data/local/tmp/rk-start-collector.sh && sh /data/local/tmp/rk-start-collector.sh"
exit /b %errorlevel%

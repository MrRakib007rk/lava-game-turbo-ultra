#!/system/bin/sh
FILE="/data/local/tmp/lava_game_fps.txt"
TMP_FILE="/data/local/tmp/lava_game_fps.tmp"
CMD_FILE="/data/local/tmp/lava_cmd.txt"
SCREENSHOT_FILE="/data/local/tmp/lava_snap.txt"
AUTO_GAMES_FILE="/data/local/tmp/lava_auto_games.txt"

touch "$FILE" "$CMD_FILE" "$SCREENSHOT_FILE" "$AUTO_GAMES_FILE" 2>/dev/null
chmod 666 "$FILE" "$CMD_FILE" "$SCREENSHOT_FILE" "$AUTO_GAMES_FILE" 2>/dev/null

while true; do
    # 1. Execute queued system commands (Turbo, Refresh Rate, Density, RAM purge, Touch Boost)
    if [ -s "$CMD_FILE" ]; then
        C=$(cat "$CMD_FILE" 2>/dev/null)
        echo "" > "$CMD_FILE" 2>/dev/null
        if [ -n "$C" ]; then
            eval "$C" >/dev/null 2>&1
        fi
    fi

    # 2. Check for screenshot trigger
    if [ -s "$SCREENSHOT_FILE" ]; then
        DEST=$(cat "$SCREENSHOT_FILE" 2>/dev/null)
        echo "" > "$SCREENSHOT_FILE" 2>/dev/null
        if [ -n "$DEST" ]; then
            mkdir -p "$(dirname "$DEST")" 2>/dev/null
            screencap -p "$DEST" 2>/dev/null
            chmod 666 "$DEST" 2>/dev/null
        fi
    fi

    # 3. Detect Foreground Active Package
    FOCUS=$(dumpsys activity activities 2>/dev/null | grep 'topResumedActivity' | sed -n 's/.*u0 \([^/]*\).*/\1/p' | head -n 1)
    if [ -z "$FOCUS" ]; then
        FOCUS=$(dumpsys window 2>/dev/null | grep 'mCurrentFocus' | sed -n 's/.*u0 \([^/]*\/[^}]*\).*/\1/p' | head -n 1)
    fi

    if [ -n "$FOCUS" ]; then
        PKG=${FOCUS%%/*}

        # Auto-Launch Dashboard Overlay if PKG is an added game in My Games
        if [ -s "$AUTO_GAMES_FILE" ] && [ "$PKG" != "com.rk.lavadashboard" ] && [ "$PKG" != "com.android.launcher3" ]; then
            if grep -q "$PKG" "$AUTO_GAMES_FILE" 2>/dev/null; then
                RUNNING=$(dumpsys window windows 2>/dev/null | grep -c 'package=com.rk.lavadashboard')
                if [ "$RUNNING" -eq 0 ]; then
                    am start-foreground-service -a com.rk.lavadashboard.START -n com.rk.lavadashboard/.OverlayService >/dev/null 2>&1
                fi
            fi
        fi

        # 4. SurfaceFlinger Game GPU Telemetry & Dual-Zone Thermal Engine
        if [ "$PKG" != "com.rk.lavadashboard" ] && [ "$PKG" != "NotificationShade" ] && [ "$PKG" != "StatusBar" ]; then
            BEST_FPS=0
            FOUND=0
            OLD_IFS=$IFS
            IFS='
'
            for L in $(dumpsys SurfaceFlinger --list 2>/dev/null | grep "$PKG" | grep -v "InputSink" | grep -v "Bounds" | grep -v "Background" | sed -e 's/^RequestedLayerState{//' -e 's/ parentId=.*//' -e 's/ relativeParentId=.*//' -e 's/}[^}]*$//'); do
                [ -z "$L" ] && continue
                FOUND=1
                F=$(dumpsys SurfaceFlinger --latency "$L" 2>/dev/null | awk '
                NR > 1 && $2 > 0 && $2 < 9223372036854775807 {
                    times[n++] = $2;
                }
                END {
                    if (n < 2) { print 0; exit; }
                    t_lat = times[n - 1];
                    t_win = t_lat - 1000000000;
                    c = 0;
                    for (i = n - 1; i >= 0; i--) {
                        if (times[i] >= t_win) c++;
                        else break;
                    }
                    print c;
                }')
                if [ -n "$F" ] && [ "$F" -gt "$BEST_FPS" ] 2>/dev/null; then
                    BEST_FPS=$F
                fi
            done
            IFS=$OLD_IFS

            if [ "$FOUND" -eq 1 ]; then
                NOW=$(date +%s)
                # Read CPU Core Temperature from HAL
                CPU_T=$(dumpsys thermalservice 2>/dev/null | grep -m 1 'mName=CPU' | sed -n 's/.*mValue=\([0-9.]*\).*/\1/p')
                [ -z "$CPU_T" ] && CPU_T="44.0"

                echo "FPS:${BEST_FPS}|GAME:${PKG}|CPU:${CPU_T}|TIME:${NOW}" > "$TMP_FILE"
                chmod 666 "$TMP_FILE" 2>/dev/null
                mv "$TMP_FILE" "$FILE"
                chmod 666 "$FILE" 2>/dev/null
            fi
        fi
    fi
    sleep 1
done

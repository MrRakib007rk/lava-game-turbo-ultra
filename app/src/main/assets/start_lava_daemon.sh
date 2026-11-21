#!/system/bin/sh
set -eu
umask 077
base=/data/local/tmp/rk-game-collector
mkdir -p "$base"
apk=$(pm path com.rk.lavadashboard | sed -n 's/^package://p' | head -1)
[ -n "$apk" ] || { echo "Install Game Turbo Ultra first."; exit 1; }
unzip -p "$apk" assets/game-fps.sh > "$base/collector.new"
[ -s "$base/collector.new" ] || { echo "Collector missing from installed APK."; exit 1; }
# Stop only the prior instance of this collector on a repeated activation.
pkill -f '^sh /data/local/tmp/rk-game-collector/collector.sh$' || true
pkill -f '^sh /sdcard/Android/data/com[.]rk[.]lavadashboard/files/game-fps[.]sh$' || true
pkill -f '^sh /data/local/tmp/rk-presented-fps[.]sh$' || true
mv "$base/collector.new" "$base/collector.sh"
nohup sh "$base/collector.sh" </dev/null >"$base/collector.log" 2>&1 &
pid=$!
for step in 1 2 3 4 5 6 7 8; do
    sleep 1
    kill -0 "$pid" 2>/dev/null || break
    if content call --uri content://com.rk.lavadashboard.samples --method status | grep -Eq "pid=$pid([,}]|$)"; then
        echo "Connected. Open a game to measure presented FPS."
        exit 0
    fi
done
cat "$base/collector.log" >&2
echo "No sample acknowledged by Game Turbo Ultra." >&2
exit 1

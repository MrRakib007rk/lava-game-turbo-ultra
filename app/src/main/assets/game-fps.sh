#!/system/bin/sh
out=/sdcard/Android/data/com.rk.lavadashboard/files
mkdir -p "$out" || exit 1
prev_layer=
prev_ns=0
prev_total=0
prev_idle=0
tick=0
temperature=-1
gpu_temp=-1
while :; do
    pkg=$(dumpsys activity activities | sed -n 's/.*topResumedActivity=.* u[0-9]* \([^ /]*\)\/.*/\1/p' | head -1)
    layer=
    if [ -n "$pkg" ]; then
        candidates=$(dumpsys SurfaceFlinger --list | grep -F "$pkg/" | grep SurfaceView | grep BLAST | grep -Ev 'Background|Bounds|InputSink')
        if [ -n "$candidates" ] && [ "$(printf '%s\n' "$candidates" | wc -l)" -eq 1 ]; then
            layer=$(printf '%s\n' "$candidates" | sed -E 's/^RequestedLayerState\{//; s/(#[0-9]+)( [^}]*)?\}$/\1/')
        fi
    fi
    fps=-1
    if [ -n "$layer" ]; then
        [ "$prev_layer" = "$layer" ] || prev_ns=0
        rows=$(dumpsys SurfaceFlinger --latency "$layer")
        matched=0
        first=0
        observed=0
        count=0
        last=0
        while read -r desired presented ready; do
            case "$presented" in ''|*[!0-9]*|9223372036854775807) continue;; esac
            [ "$presented" != 0 ] && [ "$presented" != "$last" ] || continue
            [ "$first" != 0 ] || first=$presented
            observed=$((observed+1))
            last=$presented
            [ "$matched" = 1 ] && count=$((count+1))
            [ "$last" = "$prev_ns" ] && matched=1
        done <<FRAMES
$rows
FRAMES
        if [ "$prev_ns" != 0 ] && [ "$matched" = 0 ] && [ "$(toybox expr "$first" \> "$prev_ns")" = 1 ]; then
            prev_ns=$first
            count=$((observed-1))
            matched=1
        fi
        if [ "$matched" -eq 1 ] && [ "$count" -gt 0 ]; then
            elapsed=$(toybox expr "$last" - "$prev_ns")
            if [ "$(toybox expr "$elapsed" \> 0)" = 1 ]; then
                fps=$(toybox expr "$count" \* 1000000000 / "$elapsed")
            fi
        fi
        prev_ns=$last
    fi
    if [ -f "$out/mode.request" ]; then
        read -r mode target extra < "$out/mode.request"
        rm -f "$out/mode.request"
        case "$target" in ''|*[!a-zA-Z0-9._]*) target=;; esac
        case "$mode" in performance|standard|scaled)
            if [ -n "$target" ] && [ -z "$extra" ]; then
                modes=$(cmd game list-modes "$target" 2>&1)
                desired=$mode
                [ "$desired" = scaled ] && desired=custom
                case "${modes##*available game modes: }" in
                    *"$desired"*)
                        if [ "$mode" = scaled ]; then
                            cmd game set --downscale 0.9 "$target" >/dev/null 2>&1
                        else
                            cmd game mode "$mode" "$target" >/dev/null 2>&1
                        fi
                        modes=$(cmd game list-modes "$target" 2>&1)
                        case "$modes" in *"current mode: $desired,"*) result="Android reports $desired mode";; *) result="Android did not confirm the requested mode";; esac;;
                    *) result="This firmware does not offer $desired mode for this game";;
                esac
                content call --uri content://com.rk.lavadashboard.samples --method profile --arg "$target" --extra "message:s:$result" >/dev/null
            fi;;
        esac
    fi
    busy=-1
    if read -r label user nice system idle wait irq soft steal rest < /proc/stat && [ "$label" = cpu ]; then
        total=$((user+nice+system+idle+wait+irq+soft+steal))
        idle=$((idle+wait))
        delta=$((total-prev_total))
        if [ "$prev_total" != 0 ] && [ "$delta" -gt 0 ]; then
            busy=$(((delta-idle+prev_idle)*100/delta))
        fi
        prev_total=$total
        prev_idle=$idle
    fi
    gpu=-1
    for source in /sys/class/devfreq/*mali/device/gpu_busy_percentage /sys/class/devfreq/*mali/load; do
        [ -r "$source" ] || continue
        value=$(cat "$source" 2>/dev/null)
        case "$source:$value" in */load:*%|*/gpu_busy_percentage:*) value=${value%\%};; *) continue;; esac
        case "$value" in ''|*[!0-9]*) continue;; esac
        if [ "$value" -le 100 ]; then gpu=$value; break; fi
    done
    if [ "$tick" -eq 0 ]; then
        current=$(dumpsys thermalservice | sed -n '/Current temperatures from HAL:/,/Current cooling devices from HAL:/p')
        gpu_temp=$(printf '%s\n' "$current" | sed -n '/mType=1, mName=GPU,/s/.*mValue=\([-0-9.]*\),.*/\1/p' | head -1)
        temperature=$(printf '%s\n' "$current" | sed -n '/mType=0, mName=CPU,/s/.*mValue=\([-0-9.]*\),.*/\1/p' | head -1)
    fi
    tick=$(((tick+1)%5))
    prev_layer=$layer
    sample="FPS:$fps|GAME:$pkg|BUSY:$busy|GPU:$gpu|CPU:$temperature|GPUTEMP:$gpu_temp|TIME:$(date +%s)"
    content call --uri content://com.rk.lavadashboard.samples --method publish --arg "$sample" --extra "pid:i:$$" >/dev/null || exit 1
    sleep 0.4
done

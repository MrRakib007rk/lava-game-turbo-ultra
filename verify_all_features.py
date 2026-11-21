import subprocess
import time
import json

def run_adb(cmd):
    res = subprocess.run(['adb', 'shell', cmd], capture_output=True, text=True)
    return res.stdout.strip()

print("=" * 70)
print("     LAVA GAMING DASHBOARD: COMPREHENSIVE MULTI-FEATURE AUDIT")
print("=" * 70)

# 1. BATTERY HARDWARE CHECK
print("\n[1] BATTERY & THERMAL SUBSYSTEM AUDIT:")
batt_raw = run_adb("dumpsys battery")
level = "N/A"
temp_c = "N/A"
volt_v = "N/A"
health = "N/A"
status = "N/A"
current_ua = run_adb("cat /sys/class/power_supply/battery/current_now 2>/dev/null || dumpsys battery | grep -i current")

for line in batt_raw.splitlines():
    line = line.strip()
    if line.startswith("level:"): level = line.split(":")[1].strip() + "%"
    elif line.startswith("temperature:"): temp_c = f"{float(line.split(':')[1].strip())/10.0:.1f}°C"
    elif line.startswith("voltage:"): volt_v = f"{float(line.split(':')[1].strip())/1000.0:.2f}V"
    elif line.startswith("health:"):
        h_code = line.split(":")[1].strip()
        h_names = {"2": "Good", "3": "Overheat", "4": "Dead", "5": "Over Voltage"}
        health = h_names.get(h_code, f"Code {h_code}")
    elif line.startswith("status:"):
        s_code = line.split(":")[1].strip()
        s_names = {"2": "Charging", "3": "Discharging", "5": "Full"}
        status = s_names.get(s_code, f"Code {s_code}")

print(f"  • Hardware Level       : {level}")
print(f"  • Hardware Temperature : {temp_c}")
print(f"  • Hardware Voltage     : {volt_v}")
print(f"  • Hardware Health      : {health}")
print(f"  • Battery State        : {status}")
print(f"  • Hardware Current Raw : {current_ua}")

# 2. RAM SUBSYSTEM CHECK
print("\n[2] MEMORY (RAM) SUBSYSTEM AUDIT:")
mem_raw = run_adb("cat /proc/meminfo")
mem_total_kb = 0
mem_avail_kb = 0
for line in mem_raw.splitlines():
    if line.startswith("MemTotal:"):
        mem_total_kb = int(line.split()[1])
    elif line.startswith("MemAvailable:"):
        mem_avail_kb = int(line.split()[1])

total_mb = mem_total_kb // 1024
used_mb = (mem_total_kb - mem_avail_kb) // 1024
ram_pct = int((used_mb / total_mb) * 100) if total_mb > 0 else 0
print(f"  • Hardware Total RAM   : {total_mb} MB")
print(f"  • Hardware Used RAM    : {used_mb} MB ({ram_pct}%)")
print(f"  • Hardware Free/Avail  : {mem_avail_kb // 1024} MB")

# 3. CPU CLOCKS & CORES CHECK
print("\n[3] CPU SUBSYSTEM AUDIT:")
cpu_stat1 = run_adb("cat /proc/stat | grep '^cpu '")
cores = run_adb("ls -d /sys/devices/system/cpu/cpu[0-9]* | wc -l")
max_freq_khz = run_adb("cat /sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq 2>/dev/null")
cur_freq_khz = run_adb("cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq 2>/dev/null")
platform = run_adb("getprop ro.board.platform")
soc = run_adb("getprop ro.vendor.mediatek.platform")
print(f"  • CPU Architecture     : {cores} Cores (MTK {soc} / {platform})")
if max_freq_khz:
    print(f"  • CPU Max Frequency    : {float(max_freq_khz)/1000000:.2f} GHz")
if cur_freq_khz:
    print(f"  • CPU Current Core 0   : {float(cur_freq_khz)/1000000:.2f} GHz")

# 4. GPU & SURFACEFLINGER CHECK
print("\n[4] GPU & DISPLAY VSYNC AUDIT:")
gpu_str = run_adb("dumpsys SurfaceFlinger | grep -E 'GLES:'")
sf_fps = run_adb("cat /data/local/tmp/lava_game_fps.txt 2>/dev/null")
print(f"  • Hardware GPU String  : {gpu_str}")
print(f"  • Daemon Telemetry Raw : {sf_fps}")

# 5. NETWORK PING CHECK
print("\n[5] NETWORK PING AUDIT:")
ping_raw = run_adb("ping -c 3 1.1.1.1 | grep 'rtt min/avg'")
print(f"  • ICMP RTT to 1.1.1.1  : {ping_raw}")

# 6. IN-GAME OVERLAYS & WINDOWS CHECK
print("\n[6] ACTIVE OVERLAY WINDOW AUDIT:")
windows = run_adb("dumpsys window | grep -E 'mCurrentFocus|com.rk.lavadashboard'")
print(f"  • Window Composite State:\n{windows}")

# 7. SAVED GAMER NOTES IN SHARED PREFERENCES
print("\n[7] GAMER NOTES PERSISTENCE AUDIT:")
notes_xml = run_adb("run-as com.rk.lavadashboard cat shared_prefs/lava_gamer_notes.xml 2>/dev/null || cat /data/user/0/com.rk.lavadashboard/shared_prefs/lava_gamer_notes.xml 2>/dev/null")
print(f"  • Stored Notes in Prefs:\n{notes_xml if notes_xml else '(Default blank / initialized)'}")

print("\n" + "=" * 70)
print("AUDIT EXECUTION COMPLETE")
print("=" * 70)

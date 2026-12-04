# Game Turbo Ultra v2.1.0 -- Dual-Edition Release

Lightweight (`1.56 MiB` R8-optimized), zero-ad, zero-gimmick Android Game Space, tactical HUD, and hardware telemetry suite built for near-stock Android 10-16 devices.

## Available APKs

| Edition | Filename | Target & Capabilities | Signed APK Size |
| :--- | :--- | :--- | :--- |
| **GitHub Full Edition** | `LavaGameTurbo-v2.1.0-githubFull.apk` | Full feature set: Shizuku (`UID 2000`) elevation tools + GitHub JSON OTA update checker | `1.56 MiB` (`1,631,573` bytes) |
| **Standard Android Edition** | `LavaGameTurbo-v2.1.0-playStore.apk` | Google Play compliant build: standard Android APIs only; Shizuku shell tools & OTA updater disabled | `1.56 MiB` (`1,631,573` bytes) |

## Key Features

### Standard Android APIs (Included in Both Editions)
- **3D Game Space**: 3D Cover-Flow Carousel and Reactor Core launcher views with live icon lock-in and spring animations.
- **First-Launch Setup Checklist**: Live 4-permission readiness checker (`Display Over Other Apps`, `Usage Access`, `Do Not Disturb Access`, `Modify System Settings`).
- **Tactical Glass Side-Blade & Dual-Wing Cockpit**: Landscape in-game HUD with API 31+ frosted-glass blur, brightness/volume controls, and glowing ON/OFF states.
- **Always-On Draggable Mini-Stats Strip**: Single-line translucent HUD showing live Dual-Cluster CPU clocks (Big/Little GHz), Battery Temp, RAM usage, and SurfaceFlinger FPS.
- **Pro Crosshair Studio**: Per-game hardware-accelerated reticle (Dot, Cross, Circle-Dot, Sniper T) with live X/Y pixel offset calibration on long-press.
- **Battery Diagnostics**: Live charging wattage (`W`), charging speed tier, remaining/full `mAh`, cycle count, temperature, estimated time-to-full (`Full by` clock time), and per-app usage.
- **Match History & 1080x640 PNG Cards**: Full Room telemetry archive with 1-tap shareable `1080x640` match report cards featuring dynamic device and SoC detection.
- **Gaming DND Shield, Anti-Dim, Hardware Audio EQ (with live DSP verification) & Crash-Safe State Recovery**.
- **Read-Only Anti-Cheat Risk Classifier**: Displays Tier 1 / Tier 2 / Tier 3 safety badges per game (never modifies game files).

### Optional Shizuku Elevation & OTA Updater (`LavaGameTurbo-v2.1.0-githubFull.apk` Only)
- **Real SurfaceFlinger Game FPS & 1% Low** (with 60-sample live sparkline and Android 16 BLAST `--timestats` support -- never fakes Display Hz as FPS).
- **Per-Game Android GameManager Render Scale (`90% / 85% / 75%`) & FPS Cap (`60 / 90 / 120`)**.
- **Gaming DPI Override (`wm density`)** with automatic restore on game exit or crash.
- **Hotspot-Safe Net Shield**: Background app standby throttling + Wi-Fi low-latency lock (never turns on Android Data Saver or breaks tethering).
- **Clutch Snap**: Zero-popup hardware screenshot saved directly to Gallery.
- **GitHub JSON OTA Update Checker**: Checks `update.json` over HTTPS (`24h` automatic cooldown + manual check in Settings).

## Requirements
- **OS**: Android 8.0+ minimum (`minSdk 26`), targeting Android 16 (`targetSdk 36`); `cmd game` Render Scale & FPS Cap require Android 12+.
- **Shizuku** *(optional, `githubFull` only)*: Install [Shizuku](https://shizuku.rikka.app/), pair via Wireless Debugging, and authorize inside the built-in Setup Checklist.

## Installation
1. Download either `LavaGameTurbo-v2.1.0-githubFull.apk` (recommended for Shizuku/OTA users) or `LavaGameTurbo-v2.1.0-playStore.apk` (Standard Android Edition).
2. Verify the SHA-256 hash against `SHA256SUMS.txt`.
3. Install the APK and follow the built-in **Setup Checklist** on first launch.

## Honest Hardware Note
On unrooted Android 14-16 devices with SELinux Enforcing, GPU load/clock and SoC thermal zone sysfs nodes are restricted to Root (`UID 0`) and are never faked.

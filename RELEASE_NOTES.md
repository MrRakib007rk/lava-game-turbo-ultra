# Game Turbo Ultra v2.1.0 -- GitHub Full Edition

Lightweight (`1.54 MB` R8-optimized, `1,614,266` bytes), zero-ad, zero-gimmick Android Game Space, tactical HUD, and hardware telemetry suite built for near-stock Android 10-16 devices.

## Key Features

### Standard Android APIs (Works Without Shizuku or Root)
- **3D Game Space**: 3D Cover-Flow Carousel and Reactor Core launcher views with live icon lock-in and spring animations.
- **First-Launch Setup Checklist & 3-Step Shizuku Guide**: Live 4-permission readiness checker (`Display Over Other Apps`, `Usage Access`, `Do Not Disturb Access`, `Modify System Settings`) and optional Wireless Debugging Shizuku onboarding.
- **Tactical Glass Side-Blade & Dual-Wing Cockpit**: Landscape in-game HUD with API 31+ frosted-glass blur, brightness/volume controls, and glowing ON/OFF states.
- **Always-On Draggable Mini-Stats Strip**: Single-line translucent HUD showing live Dual-Cluster CPU clocks (Big/Little GHz), Battery Temp, RAM usage, and SurfaceFlinger FPS.
- **Pro Crosshair Studio**: Per-game hardware-accelerated reticle (Dot, Cross, Circle-Dot, Sniper T) with live X/Y pixel offset calibration on long-press.
- **Battery Diagnostics**: Live charging wattage (`W`), charging speed tier, remaining/full `mAh`, cycle count, temperature, estimated time-to-full (`Full by` clock time), and per-app usage.
- **Match History & 1080x640 PNG Cards**: Full Room telemetry archive with 1-tap shareable `1080x640` match report cards featuring dynamic device and SoC detection.
- **Gaming DND Shield, Anti-Dim, Hardware Audio EQ (with live DSP verification) & Crash-Safe State Recovery**.
- **Read-Only Anti-Cheat Risk Classifier**: Displays Tier 1 / Tier 2 / Tier 3 safety badges per game (never modifies game files).

### Optional Shizuku Elevation (`uid=2000`, No Root Required)
- **Real SurfaceFlinger Game FPS & 1% Low** (with 60-sample live sparkline and Android 16 BLAST `--timestats` support -- never fakes Display Hz as FPS).
- **Per-Game Android GameManager Render Scale (`90% / 85% / 75%`) & FPS Cap (`60 / 90 / 120`)**.
- **Gaming DPI Override (`wm density`)** with automatic restore on game exit or crash.
- **Hotspot-Safe Net Shield**: Background app standby throttling + Wi-Fi low-latency lock (never turns on Android Data Saver or breaks tethering).
- **Clutch Snap**: Zero-popup hardware screenshot saved directly to Gallery.

## Requirements
- **OS**: Android 10 - Android 16 (API 29-36; `cmd game` Render Scale & FPS Cap require Android 12+).
- **Shizuku** *(optional)*: Install [Shizuku](https://shizuku.rikka.app/), pair via Wireless Debugging, and authorize inside the built-in Setup Checklist.

## Release Build Artifacts (R8 + Resource Shrinking)
- `githubFullRelease` (unsigned R8 output): `1.54 MB` (`1,614,266` bytes)
- `playStoreRelease` (unsigned R8 output): `1.52 MB` (`1,597,882` bytes)

## Installation (Signed Release)
1. Download the signed `app-githubFull-release.apk` from the release assets.
2. Verify its SHA-256 hash against `SHA256SUMS.txt`.
3. Install the APK and follow the built-in **Setup Checklist** on first launch.

## Honest Hardware Note
On unrooted Android 14-16 devices with SELinux Enforcing, GPU load/clock and SoC thermal zone sysfs nodes are restricted to Root (`UID 0`) and are never faked.

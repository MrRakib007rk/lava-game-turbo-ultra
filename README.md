# Game Turbo Ultra

[![Release](https://img.shields.io/github/v/release/MrRakib007rk/lava-game-turbo-ultra?label=release&color=00E5FF)](https://github.com/MrRakib007rk/lava-game-turbo-ultra/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/MrRakib007rk/lava-game-turbo-ultra/android-build.yml?label=android%20build)](https://github.com/MrRakib007rk/lava-game-turbo-ultra/actions)
[![Platform](https://img.shields.io/badge/Android-8.0%E2%80%9316%20(API%2026%E2%80%9336)-3DDC84)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-Proprietary-FF1744)](./LICENSE)

> **Lightweight, Zero-Ad, Hardware-Honest Android Game Space, Tactical HUD Overlay & Telemetry Suite**  
> Developed by **RK GamerXtec** | [`PRIVACY_POLICY.md`](./PRIVACY_POLICY.md) | [`TERMS.md`](./TERMS.md)

---

## Overview

**Game Turbo Ultra** is a native Android performance cockpit and gaming launcher built by **RK GamerXtec** with Java 17, Kotlin, Jetpack Compose Material 3, Room, and optional Shizuku (`UID 2000`) elevation.

Designed for Android 8.0+ (API 26–36) devices across **MediaTek, Snapdragon, Exynos, and Google Tensor** SoCs, it rejects fake "RAM booster" animations and spoofed metrics in favor of verifiable Android OS controls, dynamic `cpufreq/policy*` cluster discovery, real SurfaceFlinger frame-time sampling, hardware audio DSP verification, and crash-safe state recovery.

---

## Release Downloads (`v2.1.0`)

- **Signed GitHub Full Edition (`1.56 MiB` / `1,631,573` bytes R8-optimized)**: `LavaGameTurbo-v2.1.0-githubFull.apk` (Shizuku + GitHub JSON OTA updater)
- **Signed Standard Android Edition (`1.56 MiB` / `1,631,573` bytes R8-optimized)**: `LavaGameTurbo-v2.1.0-playStore.apk` (Google Play APIs only; Shizuku & OTA updater disabled)
- **Release Page**: [Download from GitHub Releases (`v2.1.0`)](https://github.com/MrRakib007rk/lava-game-turbo-ultra/releases/tag/v2.1.0)
- **Verify Integrity**:
  ```powershell
  Get-FileHash .\LavaGameTurbo-v2.1.0-githubFull.apk -Algorithm SHA256
  Get-FileHash .\LavaGameTurbo-v2.1.0-playStore.apk -Algorithm SHA256
  ```
  Compare against [`SHA256SUMS.txt`](./SHA256SUMS.txt):
  - `githubFull`: `eecc92896378062bef62e67b4eeb0ad3f2d515e7de8bd1b0248c031d8aa31ab4`
  - `playStore`: `533e8d83e93a0a1bf9126259f752b80976d8486a4bd51c6434dc7abbef0181d6`

---

## Key Features & Privilege Architecture

### Tier 1 — Standard Android APIs (Works Without Shizuku or Root)
- **3D Game Space Launcher**: Switch between **Reactor Core** (live-icon orbital core with 2/3-card layout) and **3D Perspective Tile Carousel** (`OverScroller` fling physics + haptic detents), plus custom app onboarding and launch animations.
- **Tactical Glass Side-Blade & Dual-Wing Cockpit**:
  - **Tactical Blade (Default)**: Right-anchored frosted-glass drawer (`<= 44%` screen width / max `340dp`) with API 31+ `FLAG_BLUR_BEHIND`, 4-card telemetry strip, live `FrameTimeSparklineView`, hardware brightness/volume sliders, 2-column glowing toggle grid, and zero-drain `ACTION_SCREEN_OFF` standby pause.
  - **Dual-Wing Cockpit (Optional)**: Full landscape telemetry cockpit selectable in Settings.
- **Always-On Draggable Mini-Stats Strip**: Compact MangoHud-style single-line translucent bar showing live SurfaceFlinger FPS, dual-cluster CPU clocks (`B:2.20 L:1.40G`), Battery Temp, and compact RAM (`used/totalG`), with screen-clamped drag persistence and Touch Lock pass-through (`FLAG_NOT_TOUCHABLE`).
- **Multi-SoC CPU Cluster Telemetry**: Dynamically discovers readable `/sys/devices/system/cpu/cpufreq/policy*` nodes sorted by `cpuinfo_max_freq` across 1-cluster, 2-cluster, and 3-cluster MediaTek, Snapdragon, Exynos, and Tensor SoCs via direct Java `FileReader` with thermal clock-drop highlighting (`#FFB300` amber under sustained heat).
- **Pro Crosshair Studio**: Hardware-accelerated center aiming reticle (`Dot`, `Cross`, `Circle-Dot`, `Sniper T`) with per-game persistence (`CrosshairPrefs`) and live X/Y pixel offset calibration on long-press.
- **Battery Diagnostics & Power Control**: Live normalized charging wattage (`W`), speed classification (`FAST` / `STANDARD` / `SLOW`), signed `mA` current, `mV` voltage, cycle count, thermal headroom, OS fuel gauge + 1.15x CV-taper fallback `"Full in ... (by h:mm a)"` ETA, and per-app drain ranking.
- **Match History & 1080x640 PNG Card Exporter**: Offline Room database archive (`MatchHistoryActivity`) with 2x2 KPI breakdown (`Avg FPS`, `1% Low`, `Peak Battery Temp`, `Throttle Events`) and 1-tap `1080x640` PNG telemetry card rendering + sharing (`BenchmarkCardRenderer`) showing dynamic `Build.MODEL` / `Build.SOC_MODEL`.
- **Esports Audio Equalizer & Gaming Protections**: 5-band hardware `Equalizer` (`2.5kHz–4kHz` footsteps tuning with live DSP readout), `NotificationListenerService` DND Shield, Call Silence (`AudioManager` + automatic exit restore), Anti-Dim brightness lock, and floating Scratchpad Notes / Web Helper.
- **Read-Only Anti-Cheat Risk Classifier**: Displays Tier 1 / Tier 2 / Tier 3 compatibility badges per title without ever modifying game files or memory.
- **First-Launch Setup Checklist**: Interactive two-pane onboarding (`SetupWizardActivity`) tracking Overlay, Usage Access, DND Policy, and Modify System Settings readiness.

### Tier 2 — Optional Shizuku Elevation (`UID 2000`, No Root Required)
> [!NOTE]
> Shizuku features are compiled only in the `githubFull` flavor (`BuildConfig.ENABLE_SHIZUKU_TOOLS = true`) and are cleanly disabled in the `playStore` flavor.

- **Real SurfaceFlinger Game FPS & 1% Low**: Frame-accurate FPS tracking (including Android 16 BLAST `--timestats` support) — **never** fakes display refresh rate as game FPS.
- **Per-Game Android GameManager Overrides**: `cmd game mode custom` + `--downscale` (`90% / 85% / 75%`) and `--fps` (`60 / 90 / 120` sync).
- **Gaming DPI Override (`wm density`)**: Per-session density scaling with crash-safe exit restoration (`GameExitStateRestorer` + `StateSnapshotEngine`).
- **Hotspot-Safe Net Shield**: Throttles background app standby buckets + holds `WIFI_MODE_FULL_LOW_LATENCY` without touching `cmd netpolicy` Data Saver so mobile hotspots stay uninterrupted.
- **Clutch Snap**: Instant shell screenshot (`screencap`) saved directly to Pictures without system confirmation popups.

> [!IMPORTANT]
> **Honest Hardware Boundary (SELinux Enforcing, Unrooted Devices)**  
> On stock Android 14–16 devices without root (`UID 0`), GPU load/clock and SoC thermal-zone sysfs paths are blocked by SELinux. Game Turbo Ultra **never fabricates** GPU% or SoC °C; it honestly displays Battery Temp, ADPF Thermal Headroom, CPU cluster clocks, RAM, and Display/Game FPS.

---

## Dual Build Flavors

| Flavor | Target Distribution | `ENABLE_SHIZUKU_TOOLS` | Root Controls |
| :--- | :--- | :---: | :---: |
| **`githubFull`** | GitHub Releases (Full Feature Set) | `true` | Optional (`UID 0` gated) |
| **`playStore`** | Google Play Standard Compliance | `false` | Hidden |

---

## Tech Stack & Specifications

| Component | Detail |
| :--- | :--- |
| **Package ID** | `com.rk.lavadashboard` |
| **Version** | `2.1` (`versionCode 4`) |
| **SDK** | `minSdk 26` (Android 8.0) / `compileSdk 36` / `targetSdk 36` (Android 16) |
| **Languages** | Java 17 + Kotlin (JVM 17) |
| **UI Architecture** | Jetpack Compose BOM `2024.10.01` (Material 3) + Hardware-Accelerated Custom Canvas Views |
| **Persistence** | AndroidX Room `2.6.1` (`TelemetryDatabase`) + `SharedPreferences` (`AppConfigStore`) |
| **Shizuku SDK** | `dev.rikka.shizuku:api` & `provider` `13.1.5` |
| **Release Build** | R8 full minification (`minifyEnabled true`, `shrinkResources true`) |

---

## Permissions Explained (`AndroidManifest.xml`)

| Permission | Purpose |
| :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Tactical Blade, Dual-Wing Cockpit, Mini-Stats Strip, Pro Crosshair, and Floating Notes/Browser |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Persistent in-game telemetry service with zero-drain `ACTION_SCREEN_OFF` pause |
| `PACKAGE_USAGE_STATS` | Foreground game detection (`auto-HUD` / state restore) and Per-App Battery Drain list |
| `ACCESS_NOTIFICATION_POLICY` | Gaming DND Shield interruption filter & Incoming Call Silence |
| `WRITE_SETTINGS` | Anti-Dim Screen Lock and in-game hardware Brightness slider |
| `MODIFY_AUDIO_SETTINGS` | 5-band Footsteps Audio Equalizer (`EsportsAudioEngine`) |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE` / `INTERNET` | Wi-Fi low-latency lock and live ping measurement |
| `KILL_BACKGROUND_PROCESSES` / `POST_NOTIFICATIONS` / `VIBRATE` / `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | RAM cleanup, HUD notification controls, UI haptics, and reliable telemetry timing |

---

## Project Structure

```text
lava-game-turbo-ultra/
├── .github/workflows/
│   └── android-build.yml                # Dual-flavor CI build workflow
├── app/
│   ├── build.gradle                     # Dual flavors (githubFull / playStore) & R8 release config
│   ├── proguard-rules.pro               # R8 keep rules for Room, Shizuku AIDL & overlay views
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/                      # Game catalog JSON & daemon shell helpers
│       ├── java/com/rk/lavadashboard/
│       │   ├── MainActivity.java        # Super Base & 3D Game Space host
│       │   ├── OverlayService.java      # In-game HUD, telemetry loop & state lifecycle
│       │   ├── benchmark/               # SessionBenchmarkRecorder & 1080x640 PNG CardRenderer
│       │   ├── gameprofile/             # SmartTuningAnalyzer & per-game profiles
│       │   ├── intelligence/            # Read-only Anti-Cheat Risk Classifier
│       │   ├── privilege/               # StateSnapshotEngine & crash-safe exit restorer
│       │   ├── scene/                   # Scene-parity MediaTek tuner UI
│       │   ├── telemetry/               # Room DB, SurfaceFlinger FPS monitor & Shizuku broker
│       │   └── ui/                      # Compose screens (Settings, Battery, Match History, Setup) & Custom Views
│       └── res/                         # App icons, strings, and FileProvider paths
├── gradle/                              # Gradle 9.1.0 wrapper & daemon toolchain config
├── LICENSE
├── README.md
├── RELEASE_NOTES.md
└── SHA256SUMS.txt
```

---

## Build from Source

### Prerequisites
- **JDK 17** (bundled Android Studio JBR or Temurin 17)
- **Android SDK 36**

### Commands (Windows PowerShell / Linux / macOS)

```powershell
git clone https://github.com/MrRakib007rk/lava-game-turbo-ultra.git
cd lava-game-turbo-ultra

# Build both flavor Debug APKs
.\gradlew assembleGithubFullDebug assemblePlayStoreDebug

# Build R8-minified Release APKs (unsigned)
.\gradlew assembleGithubFullRelease assemblePlayStoreRelease
```

---

## License & Author

- **Developer**: RK GamerXtec
- **Organization**: Xtech Technologies
- **Package**: `com.rk.lavadashboard`
- **License**: Proprietary — All Rights Reserved. See [`LICENSE`](./LICENSE).

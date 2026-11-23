# 🚀 Lava Game Turbo App (`com.rk.lavadashboard`)
## Master Project Dossier, Architectural Blueprint & AI Tracking Hub

> **Developer**: RK GamerXtec | **Organization**: Xtech Technologies  
> **Target Device**: Lava Play Ultra 5G (`LXX521`)  
> **Platform & Toolchain**: Android 15/16 (API 26–35, Target API 35), Pure Java 17, Groovy Gradle  
> **Primary Purpose**: Complete engineering reference and progress tracker for Google Gemini and AI models collaborating on the Lava Gaming Dashboard project.

---

## 1. Executive Summary & Project Profile

**Lava Game Turbo App** (Package: `com.rk.lavadashboard`, Version: `2.0`, `versionCode: 3`) is an elite, esports-grade Android gaming performance suite and real-time HUD telemetry system built specifically for the **Lava Play Ultra 5G (`LXX521`)**.

### Core Engineering Principles
1. **Pure Java 17 & Programmatic UI**: 100% built using direct Android Framework programmatic views (`ScrollView`, `LinearLayout`, `TextView`, `GradientDrawable`, native `Canvas` line charts). Zero Kotlin and zero Jetpack Compose runtime overhead.
2. **Zero External Daemon Dependencies**: Eliminates dependency on external tools (Shizuku, Scene, or PC-tethered scripts) by embedding a standalone privilege broker (`UID 2000` Wireless ADB daemon via local socket + `UID 0` Root + graceful basic API fallback).
3. **MediaTek Dimensity 7300 (`MT6878`) Native Optimization**: Deep integration with kernel FPSGO frame pacing, Mali-G615 MC2 Vulkan Game Driver, Android 15 GameManager surface downscaling (FSR), and multi-zone AIDL ThermalHAL v3 hardware monitoring.
4. **Zero-Overhead Esports HUD**: Overlay service featuring sub-8ms latency telemetry, magnetic edge snapping, and `FLAG_NOT_TOUCHABLE` ghost touch-through mode so competitive gamers suffer zero touch degradation.

---

## 2. Target Hardware Architecture: Lava Play Ultra 5G (`LXX521`)

| Component | Hardware Specification | System Integration / Kernel Path |
| :--- | :--- | :--- |
| **SoC** | MediaTek Dimensity 7300 (`MT6878`) | 4× Cortex-A78 (up to 2.50 GHz) + 4× Cortex-A55 (2.0 GHz) |
| **GPU** | Arm Mali-G615 MC2 | Driver: `com.mediatek.mt6878.gamedriver` at `/vendor/priv-app/GpuGameDriver.mt6878` |
| **Kernel Governors** | MediaTek MAGT 3.0 & FPSGO | `ro.vendor.magt.mtk_magt_support = 1`, `init.svc.fpsgo = running` |
| **Display** | 120 Hz AMOLED Display | Native 60 Hz / 120 Hz VSync switching via `settings put system peak_refresh_rate 120.0` |
| **Memory** | 6 GB LPDDR5 RAM | Real-time tracking via `ActivityManager.MemoryInfo` |
| **Thermal Subsystem** | AIDL ThermalHAL v3 Multi-Zone | CPU (Zone 0), GPU (Zone 1), Battery (Zone 2), Skin (Zone 3), NPU/TPU (Zones 9/10) |
| **Operating System** | Android 15 / 16 (API 35+) | SELinux-aware telemetry with UID 2000 daemon socket and fallback |

---

## 3. Comprehensive Feature Catalog

### 3.1. Floating Real-Time HUD Overlay (`OverlayService.java`)
- **Docked & Expanded States**: Compact pill-sized HUD that docks smoothly against screen edges, expanding into a full telemetry and tools matrix upon tap.
- **Magnetic Edge Snapping**: Physics-based smooth decelerated snapping to left or right screen borders with position persistence across reboots (`SharedPreferences`).
- **Ghost Touch-Through Mode**: Dynamically applies `WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE`, allowing 100% of screen touches, multi-finger gestures, and swipes to pass directly to games (e.g. Free Fire MAX, Call of Duty: Mobile, BGMI).
- **HUD Utilities Matrix**: Direct in-game toggles for `[MODE]` governor, `[AIM]` crosshair overlay, `[NOTE]` quick notepad, `[WEB]` floating browser, `[DND]` notification blocker, `[BENCH]` session benchmarking, `[BOOST]` memory cleaner, and `[GHOST]` touch toggle.

### 3.2. Performance Governor & MediaTek MT6878 Engine (`PerformanceGovernor.java`)
- **TURBO Mode**: Locks CPU frequencies to 2.50 GHz peak, enforces 120 Hz display refresh rate, enables Vulkan GameDriver opt-in for installed games, and configures Android 15 GameManager FSR render downscale (0.85x/0.90x) for 25–30% reduced GPU load.
- **BALANCED Mode**: Dynamic adaptive CPU frequency scaling, default display refresh rate, and standard game mode.
- **ECO Mode**: Caps display refresh rate to 60 Hz, engages battery-saver kernel scheduling, and throttles background game synchronization.
- **Vulkan Driver Opt-in**: Directly targets packages including `com.activision.callofduty.shooter`, `com.dts.freefiremax`, `com.proxima.dfm`, `com.levelinfinite.gst`, `com.mobile.legends`, `com.pubg.newstate`.

### 3.3. SurfaceFlinger True FPS Engine & Telemetry Daemon
- **SurfaceFlinger Frame Timing**: Measures actual frames presented to the display by querying `dumpsys SurfaceFlinger --latency <active_layer>`, calculating real 1% Low FPS, average FPS, and frame time variance.
- **AIDL Standalone Daemon (`ITelemetryDaemon.aidl`, `TelemetryDaemonServer.java`)**: Runs with `UID 2000` (ADB) or `UID 0` (Root) to bypass Android 15 SELinux restrictions on thermal sysfs nodes.
- **Multi-Zone Thermal Scanner (`ThermalNodeScanner.java`)**: Scans `/sys/class/thermal/thermal_zone*/type` dynamically detecting `mtktscpu`, `soc_max`, and Mali GPU thermal nodes with millidegree normalization.

### 3.4. Persistent Game Session Analytics & Room SQLite (`telemetry.data.*` & `telemetry.ui.*`)
- **Room SQLite Architecture**: Java `annotationProcessor` driven entities (`GameSessionEntity.java`, `TelemetrySampleEntity.java`, `SessionDao.java`, `TelemetryDatabase.java`).
- **Auto-Recording Engine (`GameSessionRecorder.java`)**: Automatically detects when supported games launch, logs 1 Hz telemetry metrics (FPS, CPU %, GPU %, Battery temp, voltage, ping), and closes sessions upon exit.
- **Native Canvas Analytics (`SessionAnalyticsActivity.java`, `TelemetryLineChartView.java`)**: Hardware-accelerated native 2D Canvas graphing for FPS stability curves, thermal throttling slopes, and frame time distributions.

### 3.5. Gaming DND & Notification Suppressor (`GameNotificationBlockerService.java`, `NotificationBlockerHelper.java`)
- Suppresses intrusive heads-up notifications, incoming call popups, and alert dialogs during gameplay.
- Maintains a local SQLite/memory block list and provides a review dialog (`BlockedHistoryDialog.java`) after exiting games.

### 3.6. Esports Audio Engine (`EsportsAudioEngine.java`)
- Low-latency hardware audio equalizer with custom profiles: *Footstep Enhancer*, *Gunfire Bass Punch*, *Vocal Chat Clarifier*, and *Esports Immersion*.

### 3.7. Display Resolution & DPI Manager (`GamingDpiManager.java`)
- On-the-fly display density tuning for increased gaming field of view (FOV) and touch precision.

### 3.8. Per-Game Scene Profile Automation (`SceneEngine.java`, `SceneControlActivity.java`)
- Automatically applies custom performance profiles, DPI settings, audio equalization, and overlay presets when specific game packages are detected in the foreground.

### 3.9. Cyber 3D UI & RedMagic Dashboard
- RedMagic-inspired gaming carousel view (`RedMagicCarouselView.java`, `RedMagicReactorView.java`, `RedMagicBottomBar.java`).
- Cybernetic dark theme: Deep Space Navy (`#080C1E`), Card Surface (`#101728`), Accent Electric Cyan (`#00E5FF`).

---

## 4. Complete Codebase Directory & File Inventory

```
LavaGamingDashboard/
├── app/
│   ├── build.gradle                                 # App-level dependencies (Room, Material, SQLite)
│   └── src/main/
│       ├── AndroidManifest.xml                      # Permissions, Services, Activities, Receivers
│       ├── aidl/com/rk/lavadashboard/telemetry/
│       │   └── ITelemetryDaemon.aidl                # IPC interface for elevated telemetry daemon
│       ├── assets/
│       │   ├── game-fps.sh                          # High-frequency SurfaceFlinger frame reader
│       │   └── start_lava_daemon.sh                 # Background daemon launcher script
│       ├── java/com/rk/lavadashboard/
│       │   ├── AppSelectorDialog.java               # Custom game selection dialog
│       │   ├── BenchmarkEngine.java                 # In-game benchmark and score calculation
│       │   ├── BlockedHistoryDialog.java            # Post-match notification history review
│       │   ├── BlockedNotificationItem.java         # Data model for blocked notifications
│       │   ├── CollectorSamples.java                # Telemetry sample aggregator
│       │   ├── CrosshairView.java                   # In-game customizable reticle overlay
│       │   ├── DashboardApplication.java            # Application lifecycle & database init
│       │   ├── FloatingBrowserView.java             # Movable floating web browser for guides/wiki
│       │   ├── FloatingNotesView.java               # Floating notepad for tactical notes
│       │   ├── GameNotificationBlockerService.java  # NotificationListenerService implementation
│       │   ├── GameTurboTileService.java            # Android Quick Settings tile service
│       │   ├── HudBounds.java                       # Overlay dimension and clamping math
│       │   ├── LegalPolicyDialog.java               # Terms of Service & Privacy Policy dialog
│       │   ├── MainActivity.java                    # Core dashboard hub (1,366 lines)
│       │   ├── NetworkGovernor.java                 # Ping ICMP latency & jitter measurement
│       │   ├── NotificationBlockerHelper.java       # DND policy integration helper
│       │   ├── OverlayService.java                  # Floating HUD overlay manager (Foreground Service)
│       │   ├── PerformanceGovernor.java             # Dimensity 7300 governors & FSR controller
│       │   ├── RedMagicBottomBar.java               # Cybernetic navigation bar
│       │   ├── RedMagicCarouselView.java            # 3D game card carousel
│       │   ├── RedMagicGameModel.java               # Game metadata model
│       │   ├── RedMagicReactorView.java             # Central reactor pulsating animation
│       │   ├── SplashActivity.java                  # Cyber splash launcher with hardware checks
│       │   ├── audio/
│       │   │   └── EsportsAudioEngine.java          # Android OpenSL/AudioTrack equalizer
│       │   ├── display/
│       │   │   └── GamingDpiManager.java            # Display density adjustment engine
│       │   ├── scene/
│       │   │   ├── SceneControlActivity.java        # Per-game profile editor UI
│       │   │   └── SceneEngine.java                 # Foreground game detection and rule execution
│       │   ├── telemetry/
│       │   │   ├── daemon/
│       │   │   │   └── TelemetryDaemonServer.java   # LocalSocket / AIDL daemon implementation
│       │   │   ├── data/
│       │   │   │   ├── GameSessionEntity.java       # Room table for match metadata
│       │   │   │   ├── GameSessionRecorder.java     # Automated session telemetry recorder
│       │   │   │   ├── SessionDao.java              # SQLite query interfaces
│       │   │   │   ├── TelemetryDatabase.java       # Room database declaration
│       │   │   │   └── TelemetrySampleEntity.java   # Room table for 1 Hz telemetry metrics
│       │   │   ├── engine/
│       │   │   │   ├── HardwareTelemetryEngine.java # Central telemetry polling broker
│       │   │   │   ├── SurfaceFlingerFpsMonitor.java# SurfaceFlinger frame timing calculator
│       │   │   │   └── ThermalNodeScanner.java      # Hardware sysfs thermal zone explorer
│       │   │   ├── privilege/
│       │   │   │   ├── PrivilegeManager.java        # Tier broker (Root / Wireless ADB / Shizuku / Basic)
│       │   │   │   ├── PrivilegeMode.java           # Enum of privilege tiers
│       │   │   │   └── WirelessAdbPairer.java       # Android 11+ Wireless Debugging pairing engine
│       │   │   └── ui/
│       │   │       ├── SessionAnalyticsActivity.java# Match history review and graphs UI
│       │   │       └── TelemetryLineChartView.java  # Hardware-accelerated Canvas graph view
│       │   └── ui/
│       │       ├── Cyber3DIconView.java             # Dynamic rotating 3D gaming badge
│       │       ├── DisplayColorManager.java         # MediaTek Picture Quality (PQ) color enhancer
│       │       ├── GameTurboLaunchOverlay.java      # Cinematic game launch transition animation
│       │       └── ThemeManager.java                # Global cyber palette definitions
│       └── res/
│           ├── drawable/                            # Vector drawables & brand logos
│           └── values/strings.xml                   # App strings, translations & legal copy
├── build.gradle                                     # Root project build configuration
├── settings.gradle                                  # Module configuration (`:app`)
├── gradle.properties                                # Gradle JVM memory & AndroidX settings
├── README.md                                        # User-facing project documentation
├── DEVICE-QA.md                                     # Real-device testing logs on Lava LXX521
├── SOC_GAMING_FEATURES_MEMORY.md                    # MediaTek Dimensity 7300 integration guide
└── game_turbo_ultra_master_blueprint_java.md       # Master engineering blueprint
```

---

## 5. Verified Device QA & Benchmarking Results

**Test Hardware**: LAVA LXX521 · Android 16 (Build: API 35/36 preview)  
**Target Game**: Call of Duty: Mobile (Practice Range, 61-second continuous telemetry sample)

- **FPS Stability**: 87.6 average FPS across 30 sampled intervals (Range: 73–89 FPS).
- **SurfaceFlinger Validation**: 91 SurfaceFlinger timestamps verified 90.88 instantaneous FPS against neighboring 88 FPS collector samples.
- **Display Refresh Rate**: Locked at 120.0 Hz native VSync.
- **CPU & Thermal Status**: Total device CPU load 55%–79%; CPU & GPU thermal readings maintained at 52.6 °C to 54.6 °C without triggering thermal throttling.
- **UI Responsiveness**: Tested across 105% and 130% display font scalings; tuner header cleared the status bar and buttons remained unobstructed across dual-row layouts.

---

## 6. Guidance for Future AI Models & Collaborators

When picking up development or generating new features for this project:
1. **Never introduce Kotlin or Jetpack Compose**: Maintain pure Java 17 and programmatic View construction.
2. **Never break existing features or governors**: All changes must be additive and maintain backwards compatibility.
3. **Graceful Privilege Degradation**: Always handle situations where Wireless ADB or Root permissions are ungranted by providing smooth fallbacks to standard Android SDK APIs.
4. **Target Device Awareness**: Remember the target hardware is the MediaTek Dimensity 7300 (`MT6878`) on the Lava Play Ultra 5G (`LXX521`).

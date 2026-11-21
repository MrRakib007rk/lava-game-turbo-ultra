# Game Turbo Ultra (`com.rk.lavadashboard`) — Master Engineering Blueprint

## 1. Executive Summary & Inspected Codebase Profile

**Game Turbo Ultra** (Developer: **RK GAMERXTEC • XTECH TECHNOLOGIES**) is being upgraded into a **fully independent, zero-dependency** gaming telemetry and benchmarking suite for the **Lava Play Ultra 5G (`LXX521`)**.

Instead of relying on external apps like **Shizuku** or **Scene**, this blueprint embeds a standalone privilege daemon (`UID 2000` built-in Wireless ADB + `UID 0` Root + optional Shizuku fallback), live MediaTek Dimensity 7300 thermal/FPS polling, persistent Room SQLite session logging, and native `Canvas` post-game performance graphs directly into your existing Java codebase.

### Verified Project Snapshot
| Property | Verified Value |
| :--- | :--- |
| **Namespace / Application ID** | `com.rk.lavadashboard` |
| **App Label & Version** | `Game Turbo Ultra` (`versionCode 3`, `versionName '2.0'`) |
| **Build System & Language** | Groovy DSL (`build.gradle` / `app/build.gradle`), **Pure Java 17** |
| **SDK Targets** | `minSdk 26`, `compileSdk 35`, `targetSdk 35` (Android 15) |
| **UI Framework** | **Programmatic Android Views** (`ScrollView`, `LinearLayout`, `TextView`, `GradientDrawable`, `Canvas`) — No Kotlin / No Jetpack Compose |
| **Color Palette** | Background `0xFF080C1E`, Card `0xFF101728`, Inner Surface `0xFF172033`, Overlay `0xFF10181E`, Accent Electric Cyan `0xFF00E5FF` |
| **Existing Activities** | `SplashActivity.java`, `MainActivity.java` (1,366 lines) |
| **Existing Services** | `OverlayService.java` (`foregroundServiceType="specialUse"`), `GameNotificationBlockerService.java` (`NotificationListenerService`) |
| **Existing Core Engines** | `PerformanceGovernor.java`, `NetworkGovernor.java`, `NotificationBlockerHelper.java`, `BenchmarkEngine.java` |

> **Zero-Deletion Mandate:** Never delete or break existing controls, governors, `LavaMatchHistory.txt` / `.csv` exports, `showBenchmarkReportDialog()`, or HUD buttons (`[MODE]`, `[AIM]`, `[NOTE]`, `[WEB]`, `[DND]`, `[BENCH]`, `Capture`, `[BOOST]`, `[GHOST]`, `Close`). **No AI chatbot / Lavabot** is included.

---

## 2. Target Hardware Profile — Lava Play Ultra 5G (`LXX521`)

| Hardware Component | Specification | Telemetry Implementation |
| :--- | :--- | :--- |
| **Operating System** | Android 15 (API 35) | SELinux blocks `/sys/class/thermal/` for normal apps; requires `UID 2000` (Built-in ADB) or `UID 0` (Root) daemon. |
| **SoC / CPU** | MediaTek Dimensity 7300 (`MT6878`) — 4× Cortex-A78 + 4× Cortex-A55 | Dynamically scan `/sys/class/thermal/thermal_zone*/type` (`mtktscpu`, `soc_max`) and convert millidegrees (`raw > 1000 ? raw / 1000f : raw`). |
| **GPU** | Arm Mali-G615 MC2 | Query `gpu` / `mali` thermal zones plus `/sys/module/ged/parameters/gpu_busy` or `/sys/class/misc/mali0/device/utilization`. |
| **RAM** | 6 GB LPDDR5 | `ActivityManager.MemoryInfo` (`totalMem - availMem`). Native `Canvas` graphs keep RAM overhead minimal. |
| **Display** | 120 Hz AMOLED | `dumpsys SurfaceFlinger --latency <activeLayer>` computes true frame intervals against 8.33 ms (120 Hz), 11.11 ms (90 Hz), and 16.67 ms (60 Hz) budgets. |
| **Battery & Power** | 5000 mAh | `BatteryManager` (`EXTRA_LEVEL`, `EXTRA_TEMPERATURE`, `EXTRA_VOLTAGE`, `EXTRA_HEALTH`, `BATTERY_PROPERTY_CURRENT_NOW`) + `PowerManager.getCurrentThermalStatus()`. |

---

## 3. System Architecture & Exact Codebase Integration Map

```text
┌─────────────────────────────────────────────────────────────────────────┐
│             GAME TURBO ULTRA — EXISTING JAVA ARCHITECTURE               │
│  [MainActivity.java]   [OverlayService.java]   [BenchmarkEngine.java]   │
│  [PerformanceGovernor] [NetworkGovernor]       [GameNotificationBlocker]│
└────────────────────────────────────┬────────────────────────────────────┘
                                     │ Plugs into exact hooks below
┌────────────────────────────────────▼────────────────────────────────────┐
│         NEW MODULAR ENGINE (com.rk.lavadashboard.telemetry.*)           │
│                                                                         │
│  1. Privilege Broker (.privilege)                                       │
│     ├── Tier 1: Root (su) ──────────────────────► UID 0 (Full /sys/)    │
│     ├── Tier 2: Built-In Wireless ADB Daemon ───► UID 2000 (LocalSocket)│
│     ├── Tier 3: Shizuku API (13.1.5) ───────────► UID 2000 (Fallback)   │
│     └── Tier 4: BASIC_API ──────────────────────► Safe Fallback         │
│                                                                         │
│  2. Hardware & FPS Engine (.engine)                                     │
│     ├── ThermalNodeScanner ────► Dimensity 7300 CPU & Mali-G615 °C      │
│     ├── SurfaceFlingerFpsMonitor ► Live FPS, 1% Low, Frame Time, GPU %  │
│     └── HardwareTelemetryEngine ► LiveMetrics snapshot (1 Hz)           │
│                                                                         │
│  3. Persistent Session Logger (.data)                                   │
│     └── Room SQLite (Java annotationProcessor) + GameSessionRecorder    │
│                                                                         │
│  4. Analytics UI (.ui)                                                  │
│     └── SessionAnalyticsActivity + Native Canvas TelemetryLineChartView │
└─────────────────────────────────────────────────────────────────────────┘
```

### Exact Line Hooks in Your Existing Files
| File | Exact Lines / Method | Integration Action |
| :--- | :--- | :--- |
| `OverlayService.java` | `#L220-L245` (`onCreate`) | Initialize `HardwareTelemetryEngine.getInstance(this)`. |
| `OverlayService.java` | `#L350-L380` (`stopOverlay` / `onDestroy`) | Cleanly release telemetry daemon connections. |
| `OverlayService.java` | `#L460-L475` (`toggleBenchmark`) | Mirror manual start/stop into `GameSessionRecorder.getInstance(this)`. |
| `OverlayService.java` | `#L475-L495` (`showBenchmarkReportDialog`) | Add `"View Graphs"` button launching `SessionAnalyticsActivity` with `lastSavedSessionId`. |
| `OverlayService.java` | `#L1040-L1104` (`sampleTelemetry`) | Append `1% LOW`, `CPU °C`, `GPU °C`, and `WATTS` to `fullText` / `miniText` while preserving `mini_extra_0..5`. |
| `OverlayService.java` | `#L1065-L1095` (`sampleTelemetry`) | Mirror auto-recording start, 1 Hz sample, and 6-second auto-stop into `GameSessionRecorder`. |
| `OverlayService.java` | `#L1170-L1220` (`readSurfaceFlingerGameFps`) | Query `HardwareTelemetryEngine` first; keep `/data/local/tmp/lava_game_fps.txt` as secondary fallback. |
| `MainActivity.java` | Directly below `headerCard` (`#L120+`) | Insert Engine Mode & Wireless ADB Pairing Card + `"SESSION BENCHMARKS & GRAPHS"` launcher card. |

---

## 4. Workspace Guardrail File for Antigravity

Save this file at **`.agent/rules/lava-booster-guardrails.md`** in your project root (`C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/LavaGamingDashboard/.agent/rules/lava-booster-guardrails.md`) before running Master Prompt 1:

```markdown
# Game Turbo Ultra (com.rk.lavadashboard) — Agentic Engineering Guardrails

1. **Language & UI Stack Match**: Write all new code in **Java (Java 17)** using **Programmatic Android Views** (`LinearLayout`, `ScrollView`, `TextView`, `GradientDrawable`, `Canvas`) to match `MainActivity.java` and `OverlayService.java`. Do NOT introduce Kotlin or Jetpack Compose.
2. **Zero Deletion Policy**: NEVER delete, overwrite, or break existing features in `MainActivity.java`, `SplashActivity.java`, `OverlayService.java`, `BenchmarkEngine.java`, `GameNotificationBlockerService.java`, `PerformanceGovernor`, `NetworkGovernor`, or `NotificationBlockerHelper`. Do NOT add any AI assistant or chatbot features (no Lavabot).
3. **Exact Visual Identity & Copyright Safety**: Match the app's existing palette—Deep Space Navy (`0xFF080C1E`), Card Surface (`0xFF101728`), Secondary Surface (`0xFF172033`), Overlay (`0xFF10181E`), and Electric Cyan (`0xFF00E5FF`)—using original Material/Canvas components. Do NOT copy any assets, icons, package names, or decompiled code from third-party apps (e.g., Scene or Shizuku).
4. **Target Hardware Profile**: Optimize for Lava Play Ultra 5G (`LXX521`), MediaTek Dimensity 7300 (4x Cortex-A78 + 4x Cortex-A55), Arm Mali-G615 MC2, 6 GB RAM, 120 Hz AMOLED, Android 15 (API 35).
5. **Graceful Privilege Degradation**: All elevated telemetry (`UID 2000` built-in ADB daemon / Shizuku / Root) MUST fall back cleanly to standard Android APIs (`BatteryManager`, `PowerManager.getCurrentThermalStatus()`, `ActivityManager`, `Choreographer`) without crashing when ADB/Root is inactive.
6. **Build Verification**: Run `gradlew.bat assembleDebug` via the terminal tool after every phase and fix any compilation or Room `annotationProcessor` errors before finishing.
```

---

## 5. Sequential Master Prompts for Antigravity (Gemini 3.8 Flash)

Run these **5 prompts one by one** in Android Studio's Antigravity panel. Set Gemini 3.8 Flash thinking level to **High** for Phases 1–3, and **Medium** for Phases 4–5. Verify `gradlew.bat assembleDebug` succeeds after each phase before starting the next.

### Master Prompt 1 — Dependencies & Standalone Privilege Broker (Java)
```text
Inspect `build.gradle`, `app/build.gradle`, and `app/src/main/AndroidManifest.xml` without modifying existing classes.

Phase 1 Task — Add Java Dependencies & Build the Standalone Privilege Broker in `com.rk.lavadashboard.telemetry.privilege`:
1. Update `app/build.gradle` (Groovy DSL, Java 17) to enable `buildFeatures { aidl = true }` and add:
   - Room for Java: `implementation "androidx.room:room-runtime:2.6.1"` and `annotationProcessor "androidx.room:room-compiler:2.6.1"`
   - Shizuku API (optional fallback): `implementation "dev.rikka.shizuku:api:13.1.5"` and `implementation "dev.rikka.shizuku:provider:13.1.5"`
2. Create `app/src/main/aidl/com/rk/lavadashboard/telemetry/ITelemetryDaemon.aidl` exposing:
   - `String readSysNode(String path);`
   - `String runShellCommand(String cmd);`
   - `float[] getSurfaceFlingerStats(String layerName);`
3. Create pure Java classes in `com.rk.lavadashboard.telemetry.privilege`:
   - `PrivilegeMode` enum: `ROOT`, `BUILT_IN_ADB`, `SHIZUKU`, `BASIC_API`.
   - `PrivilegeManager` (Singleton): Detects and binds to the highest available privilege tier in order:
     a) Root (`su -c id`)
     b) Built-in Wireless Debugging ADB daemon (`app_process` server over `LocalServerSocket` / `LocalSocket` named `"rk_lava_telemetry_daemon"` so Game Turbo Ultra works independently without any external app)
     c) Shizuku (`Shizuku.pingBinder()`)
     d) `BASIC_API` fallback.
   - `WirelessAdbPairer`: Uses Android's `NsdManager` (`_adb-tls-pairing._tcp` and `_adb-tls-connect._tcp`) + TLS pairing protocol so users can pair Wireless Debugging using a 6-digit pairing code directly inside Game Turbo Ultra.
   - Register `rikka.shizuku.ShizukuProvider` in `AndroidManifest.xml` without altering existing activities or services.

Run `gradlew.bat assembleDebug` to verify compilation.
```

### Master Prompt 2 — Dimensity 7300 Hardware & SurfaceFlinger Engine + `OverlayService` Hook
```text
Phase 2 Task — Build `HardwareTelemetryEngine` & Wire Into `OverlayService.java`:
1. Create pure Java classes in `com.rk.lavadashboard.telemetry.engine`:
   - `ThermalNodeScanner`: Uses `PrivilegeManager` (`UID 2000` / `UID 0`) to scan `/sys/class/thermal/thermal_zone*/type` and dynamically map MediaTek Dimensity 7300 thermal zones (`mtktscpu`, `soc_max`, `gpu`, `mali`, `battery`), caching their exact sysfs paths and converting millidegrees (`raw > 1000 ? raw / 1000f : raw`).
   - `SurfaceFlingerFpsMonitor`: Queries active top game layer (`dumpsys window windows`) and runs `dumpsys SurfaceFlinger --latency <layer>` via `PrivilegeManager` to compute true FPS (up to 120 Hz), `fps1PercentLow`, and `avgFrameTimeMs`, plus GPU utilization from MediaTek Mali sysfs nodes (`/sys/module/ged/parameters/gpu_busy` or `/sys/class/misc/mali0/device/utilization`) when available.
   - `HardwareTelemetryEngine` (Singleton): Combines `ThermalNodeScanner`, `SurfaceFlingerFpsMonitor`, `BatteryManager` (current mA, voltage mV, health, wattage), and `PowerManager.getCurrentThermalStatus()` into an immutable `LiveMetrics` object (`fps`, `fps1PercentLow`, `frameTimeMs`, `cpuTempC`, `gpuTempC`, `gpuLoadPct`, `activeGamePkg`, `powerWatts`, `thermalStatus`, `PrivilegeMode mode`) exposed via `getLatestMetrics()`.
2. Hook into `OverlayService.java` non-destructively:
   - Initialize `HardwareTelemetryEngine.getInstance(this)` in `onCreate()` (`#L220-L245`) and release it in `stopOverlay()` / `onDestroy()` (`#L350-L380`).
   - Inside `readSurfaceFlingerGameFps()` (`#L1170-L1220`), query `HardwareTelemetryEngine` first so `GameFpsInfo` receives live `fps`, `cpuTemp`, `gpuTemp`, `gpuLoad`, and `game` directly from the daemon—keeping the existing `/data/local/tmp/lava_game_fps.txt` file reader as a secondary fallback.

Run `gradlew.bat assembleDebug` to verify compilation.
```

### Master Prompt 3 — Room Session Database & `BenchmarkEngine` Bridge
```text
Phase 3 Task — Build Persistent Room Session Logging & Bridge `BenchmarkEngine.java`:
Inspect `BenchmarkEngine.java` and `OverlayService.java` (#L455-L495 and #L1065-L1095) without breaking any existing text/CSV exports, SharedPreferences keys, or `OnBenchmarkFinishedListener` callbacks.

1. Create Java Room database classes in `com.rk.lavadashboard.telemetry.data`:
   - `GameSessionEntity`: `sessionId` (`@PrimaryKey(autoGenerate = true)`), `packageName`, `gameName`, `startTimeMillis`, `endTimeMillis`, `durationSeconds`, `avgFps`, `minFps`, `maxFps`, `fps1PercentLow`, `avgFrameTimeMs`, `peakCpuTemp`, `peakGpuTemp`, `peakBatteryTemp`, `batteryStartPct`, `batteryEndPct`, `batteryDrainPercent`, `avgPowerWatts`, `throttlingEventsCount`.
   - `TelemetrySampleEntity`: `id` (`@PrimaryKey(autoGenerate = true)`), `sessionId` (ForeignKey to `GameSessionEntity` with `CASCADE`), `elapsedSeconds`, `fps`, `frameTimeMs`, `cpuTemp`, `gpuTemp`, `batteryTemp`, `powerWatts`, `thermalStatus`.
   - `SessionDao`: Queries for `getAllSessionsNewestFirst()`, `getSessionById(long id)`, `getSamplesForSession(long sessionId)`, `insertSession(...)`, `updateSession(...)`, `insertSample(...)`, and `deleteSession(long sessionId)`.
   - `TelemetryDatabase` (`RoomDatabase` singleton) backed by a dedicated single-thread `ExecutorService` for all asynchronous SQLite writes.

2. Create `GameSessionRecorder` (Singleton) in `com.rk.lavadashboard.telemetry.data`:
   - `startSession(Context context, String gameName, float batteryTempC, int batteryLevel)`: Inserts an initial `GameSessionEntity` row asynchronously and tracks `activeSessionId`.
   - `recordSample(Context context, int fps, float batteryTempC, int batteryLevel)`: Pulls live `cpuTempC`, `gpuTempC`, `frameTimeMs`, `powerWatts`, and `thermalStatus` from `HardwareTelemetryEngine.getInstance(context).getLatestMetrics()` and inserts a 1Hz `TelemetrySampleEntity` row asynchronously.
   - `stopSession(Context context, float endBatteryTempC, int endBatteryLevel)`: Computes final averages, true 1st-percentile 1% Low FPS, peak CPU/GPU/Battery temperatures, average wattage, and thermal throttling count, then updates `GameSessionEntity` in Room.
   - `cancelSession()`: Deletes any aborted/empty session cleanly.
   - `getLastSavedSessionId()`: Returns the most recently finalized `sessionId` (`long`).

3. Bridge into `OverlayService.java` non-destructively:
   - Keep `BenchmarkEngine.startSession(...)`, `BenchmarkEngine.recordSample(...)`, and `BenchmarkEngine.stopAndGenerateReport(...)` completely intact so existing TXT/CSV exports and `showBenchmarkReportDialog(reportCard)` continue working unchanged.
   - Mirror each lifecycle call into `GameSessionRecorder.getInstance(this)` at:
     * Manual start/stop inside `toggleBenchmark()` (`#L460-L475`).
     * Auto-session start/sample/stop inside `sampleTelemetry()` (`#L1065-L1095`).
   - Inside `showBenchmarkReportDialog(String reportCard)` (`#L475-L495`), add a button `"View Graphs"` that launches `SessionAnalyticsActivity` (passing `lastSavedSessionId` via Intent extra with `FLAG_ACTIVITY_NEW_TASK`), or gracefully shows a toast if Phase 5 is not yet wired.

Run `gradlew.bat assembleDebug` to verify zero compilation or Room `annotationProcessor` errors.
```

### Master Prompt 4 — Wireless ADB Activation Card & HUD Telemetry Upgrade
```text
Phase 4 Task — Add Privilege Activation UI to `MainActivity.java` & Upgrade `OverlayService.java` Readouts:
Read `MainActivity.java` and `OverlayService.java` carefully first so zero existing cards, governors, or HUD buttons are removed or altered.

1. **Engine Status & Wireless ADB Pairing Card in `MainActivity.java`**:
   - Directly below `headerCard` in `MainActivity.java`, add a sleek status card matching `createCard(0xFF101728, 0xFF00E5FF, dp(1.5f))` displaying the active telemetry mode (`ROOT`, `BUILT-IN ADB`, `SHIZUKU`, or `BASIC API`) and live CPU/GPU thermal sensor readiness.
   - Tapping the card opens a dark-themed programmatic `AlertDialog` showing status indicators for Root, Built-in Wireless ADB, and Shizuku, an inline 6-digit Pairing Code + Port input wired to `WirelessAdbPairer`, a "Connect / Start Daemon" button, and a button to launch Android Developer Options (`Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS`).

2. **Enhanced HUD Readout in `OverlayService.java`**:
   - In `sampleTelemetry()` (`#L1040-L1104`), include `1% LOW` FPS, `CPU °C`, `GPU °C`, and `WATTS` cleanly inside `snap.fullText`, and allow `miniText` to display live `CPU °C` and `GPU °C` with thermal color cues (Green <42°C, Amber 42–46°C, Red >46°C) whenever valid temperatures (`> 0°C`) are detected, preserving all existing `mini_extra_0..5` preferences and footer buttons.

Run `gradlew.bat assembleDebug` to verify compilation.
```

### Master Prompt 5 — Scene-Style Post-Game Graphs (`Canvas` Views)
```text
Phase 5 Task — Build Post-Game Performance & Thermal Graph UI in `com.rk.lavadashboard.telemetry.ui`:
1. Create `SessionAnalyticsActivity.java` (registered in `AndroidManifest.xml`) using pure programmatic Android Views matching `MainActivity.java`'s exact color scheme (`0xFF080C1E` background, `0xFF101728` cards, `0xFF172033` inner panels, `0xFF00E5FF` Electric Cyan accents, `Typeface.MONOSPACE` labels).
2. Create a custom hardware-accelerated `TelemetryLineChartView extends View` using Android `Canvas`, `Path`, `Paint`, and `LinearGradient` (zero external chart library bloat) with touch-to-scrub inspection showing exact timestamped readouts:
   - **Chart 1 (FPS & Frame Stability)**: Electric Cyan (`0xFF00E5FF`) line plot of FPS over time, dashed Average FPS reference line, and summary stat pills (`AVG FPS`, `1% LOW`, `AVG FRAME TIME ms`).
   - **Chart 2 (CPU / GPU / Battery Thermal Curve)**: Multi-line chart plotting CPU Temp (`0xFFFF4D4D`), GPU Temp (`0xFF00E5FF`), and Battery Temp (`0xFFFFB800`) with thermal throttling markers and peak temperature badges.
   - **Chart 3 (Power & Battery Health Summary)**: Displays average power draw (`W`), current (`mA`), voltage (`mV`), battery health status, and total session battery drain (`%`).
3. Add a `"SESSION BENCHMARKS & GRAPHS"` card button in `MainActivity.java` that opens `SessionAnalyticsActivity`, and ensure the `"View Graphs"` button in `OverlayService.showBenchmarkReportDialog()` opens the matching session directly.

Run `gradlew.bat assembleDebug` and verify zero errors.
```

---

## 6. Safe Device-Level ADB Inspection Commands (Lava Play Ultra 5G)

If any Dimensity 7300 thermal sensor or game layer shows `N/A` during testing, run these read-only commands in Android Studio's Terminal and paste the output into Antigravity:

```bash
# 1. List all Dimensity 7300 thermal zones and live millidegree readings
adb shell 'for z in /sys/class/thermal/thermal_zone*; do echo "$z: $(cat $z/type 2>/dev/null) = $(cat $z/temp 2>/dev/null)"; done'

# 2. Check active game SurfaceFlinger layer names while a game is open
adb shell dumpsys SurfaceFlinger --list | grep -iE "SurfaceView|BLAST"

# 3. Check MediaTek Mali-G615 GPU utilization node
adb shell cat /sys/module/ged/parameters/gpu_busy
```

---

## 7. On-Device Wireless Debugging Activation Checklist (Android 15)

- [ ] **Connect to Wi-Fi:** Android 15 requires an active Wi-Fi connection (or hotspot) for Wireless Debugging mDNS pairing.
- [ ] **Start Pairing Listener:** Open **Game Turbo Ultra** → Tap **Engine Status** → Tap **Start Wireless Pairing**.
- [ ] **Enable Developer Options:** Open **Settings → System → Developer options** → Enable **USB debugging** and **Wireless debugging** (check *Always allow on this network*).
- [ ] **Pair with 6-Digit Code:** Tap the text **Wireless debugging** → **Pair device with pairing code** → Keep the popup open (use Split Screen) → Enter the 6-digit code and 5-digit port into Game Turbo Ultra → Tap **Pair**.
- [ ] **Start Daemon:** Return to Game Turbo Ultra → Tap **Connect / Start Daemon** → Verify badge switches to **BUILT-IN ADB** and live **CPU °C / GPU °C / FPS** appear in your HUD.
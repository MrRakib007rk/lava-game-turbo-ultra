# MediaTek Dimensity 7300 (MT6878) — Gaming Features Memory & Integration Spec

**Device Target**: Lava Play Ultra 5G (`LXX521`)  
**SoC**: MediaTek Dimensity 7300 (`MT6878`)  
**GPU**: Arm Mali-G615 MC2 (Driver: `com.mediatek.mt6878.gamedriver` at `/vendor/priv-app/GpuGameDriver.mt6878`)  
**OS**: Android 15 / 16 (API 35+)  
**App**: Game Turbo Ultra (`com.rk.lavadashboard`)

---

## 1. Verified Hardware & Kernel Capabilities

### 1. MediaTek MAGT 3.0 & FPSGO Kernel Governor
* **Status**: `ro.vendor.magt.mtk_magt_support = 1`, `init.svc.fpsgo = running`
* **Function**: Real-time kernel frame pacing and workload predictor that balances CPU/GPU frequency allocations to eliminate micro-stutters and frame drops.
* **Command**:
  ```bash
  cmd game mode performance <package_name>
  ```
* **Lava Game Turbo Module**: `PerformanceGovernor.setMode()` -> **"FPSGO Dynamic Frame Lock"**

---

### 2. MediaTek Updatable Game Driver (`com.mediatek.mt6878.gamedriver`) & Vulkan
* **Status**: Mali-G615 Vulkan Game Driver installed at `/vendor/priv-app/GpuGameDriver.mt6878`
* **Function**: Enables device-optimized Mali Vulkan driver over generic OpenGL pipeline.
* **Command**:
  ```bash
  settings put global game_driver_all_apps 1
  settings put global updatable_driver_all_apps 1
  settings put global updatable_driver_production_opt_in_apps com.proxima.dfm,com.levelinfinite.gst,com.activision.callofduty.shooter,com.dts.freefiremax,com.garena.game.ffi,com.pubg.newstate,com.mobile.legends,com.winlator.banner,com.limelight
  ```
* **Lava Game Turbo Module**: `PerformanceGovernor.MODE_TURBO` / `syncAutoGames()` -> **"Vulkan GameDriver Turbo"**

---

### 3. Android 15 GameManager Resolution Downscaler (FSR / Super Resolution)
* **Status**: Supported via Android `GameManagerService` (`dumpsys game`)
* **Function**: Intercepts the game surface and renders at custom downscale (e.g., `0.85x` or `0.90x`) while preserving full-resolution HUD/UI, freeing up 25–30% GPU overhead.
* **Commands**:
  ```bash
  cmd game mode custom <package_name>
  cmd game set --downscale 0.85 <package_name>
  ```
* **Lava Game Turbo Module**: `PerformanceGovernor.launchGameWithTurbo()` -> **"Super Resolution / FSR Downscale"**

---

### 4. 120 Hz AMOLED Display Refresh Lock
* **Status**: Display hardware supports 60 Hz and 120 Hz native VSync.
* **Function**: Eliminates frame rate oscillation and cuts input latency to 8.33 ms.
* **Commands**:
  ```bash
  settings put system min_refresh_rate 120.0
  settings put system peak_refresh_rate 120.0
  ```
* **Lava Game Turbo Module**: `PerformanceGovernor.MODE_TURBO` -> **"120 FPS Ultra Refresh Lock"**

---

### 5. Multi-Zone Thermal Guardian (AIDL ThermalHAL v3)
* **Sensors Audited**:
  * `CPU` (Zone 0): 74 °C throttling warning / 90 °C critical
  * `GPU` (Zone 1): 74 °C throttling warning / 90 °C critical
  * `BATTERY` (Zone 2): 50 °C warning / 55 °C severe / 60 °C max
  * `SKIN` (Zone 3): 43 °C surface threshold
  * `NPU` / `TPU` (Zones 9/10): 74 °C / 85 °C
  * `POWER_AMPLIFIER` (Zone 5): 68 °C threshold
  * `USB_PORT` (Zone 4)
* **Cooling Devices**:
  * `devfreq-13000000.mali`
  * `charger-cooler`
  * `lcd-backlight`
  * `wifi-cooler`
* **Lava Game Turbo Module**: `ThermalNodeScanner` / `HardwareTelemetryEngine` -> **"Smart Thermal Guardian"**

---

### 6. MediaTek Picture Quality Engine (PQ Visual Enhancer)
* **Status**: `ro.vendor.pq.mtk_disp_color_support = 1`, `tdshp_support = 1`
* **Function**: Hardware color saturation, dynamic contrast and sharpness optimization for esports visibility.
* **Lava Game Turbo Module**: **"Esports Color & Clarity Booster"**

---

## 2. Command Quick Reference

| Feature | Action / Command | Purpose |
| :--- | :--- | :--- |
| **120 FPS VSync Lock** | `settings put system peak_refresh_rate 120.0` | Locks display to 120 Hz; cuts input lag to 8.33 ms |
| **FSR Render Downscale** | `cmd game mode custom <pkg>`<br>`cmd game set --downscale 0.85 <pkg>` | 25–30% lower GPU render load for higher sustained FPS |
| **Vulkan GameDriver** | `settings put global game_driver_all_apps 1` | Forces optimized Mali-G615 driver |
| **FPSGO Kernel Pacing** | `cmd game mode performance <pkg>` | Eliminates jitter and frame pacing dips |
| **Multi-Zone Thermal HUD**| AIDL ThermalHAL Polling | Real-time CPU, GPU, NPU, TPU & Battery °C HUD |

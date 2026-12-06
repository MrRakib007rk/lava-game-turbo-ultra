# Privacy Policy -- Game Turbo Ultra

**Effective Date:** December 5, 2026  
**Developer:** RK GamerXtec  
**Application:** Game Turbo Ultra (`com.rk.lavadashboard`)  
**Repository & Support:** [https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues](https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues)

---

## 1. Overview & Privacy-First Commitment

Game Turbo Ultra ("the App") is built as an offline-first Android performance dashboard, game launcher, and real-time hardware telemetry overlay developed by **RK GamerXtec**.

- **Zero Ads:** The App contains no third-party advertising SDKs.
- **Zero Ad Tracking or Behavioral Analytics:** We do not embed Google Analytics, Firebase Analytics, crash-harvesting trackers, or advertising identifiers (AAID).
- **No Sale or Broker Sharing of Data:** We never sell, rent, or monetize user data.

---

## 2. Data Stored Strictly On-Device

The following operational data is processed and stored exclusively in local app storage (Android `SharedPreferences` and local AndroidX Room database `TelemetryDatabase`) on your device and is **never uploaded** to any server operated by RK GamerXtec:

- **Gameplay & Hardware Telemetry:** FPS samples, 1% low frame-rate metrics, frame-time stability curves, battery temperature, battery charge/discharge current (`mA`) and voltage (`mV`), CPU cluster clock frequencies (`cpufreq`), RAM usage, and match benchmark summaries.
- **Installed App List (`QUERY_ALL_PACKAGES` / `ACTION_MAIN` Launcher Query):** Queried strictly on-device to let you choose installed games for your Game Space launcher, per-game profiles, and Gaming Notification Shield rules. This app list never leaves your phone.
- **User Preferences & Profiles:** Theme choices, Crosshair Studio coordinates, Floating Scratchpad notes, Quick Settings tile state, and notification-blocker rules (including on-device blocked notification summaries when Gaming DND Shield is active).
- **Exported Match Reports:** PNG telemetry cards (`1080x640`) saved to device Pictures or shared only when you explicitly tap Share/Export.

---

## 3. Permissions Disclosure

- **`SYSTEM_ALERT_WINDOW` (Display over other apps):** Draws the floating Tactical Blade, Dual-Wing Cockpit, Mini-Stats Strip, Custom Crosshair, Floating Notes, and Mini Web Helper over games.
- **`FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`:** Keeps live performance telemetry active during gaming sessions and pauses automatically when the screen turns off (`ACTION_SCREEN_OFF`).
- **`PACKAGE_USAGE_STATS` (Usage Access):** Detects foreground game launches/exits for auto-HUD activation, crash-safe display/DPI/brightness restoration, and per-app battery drain ranking.
- **`POST_NOTIFICATIONS`:** Displays persistent HUD controls (Ghost Lock, Aim Toggle, Stop).
- **`ACCESS_NOTIFICATION_POLICY` / `BIND_NOTIFICATION_LISTENER_SERVICE`:** Silences/blocks selected notifications and incoming call ringtones during gameplay and restores prior state on exit.
- **`WRITE_SETTINGS`:** Powers Anti-Dim screen brightness locking and in-HUD brightness adjustments.
- **`MODIFY_AUDIO_SETTINGS`:** Drives the 5-band Footsteps Audio Equalizer using Android `AudioEffect`.
- **`INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE`:** Measures live ping latency during gaming, manages Wi-Fi low-latency mode, and (in the `githubFull` edition only) checks GitHub for app updates and verifies Pro trial/license status.

---

## 4. Edition Differences: Network & Licensing Disclosures

Game Turbo Ultra is distributed in two build flavors:

### A. Google Play Edition (`playStore`)
- Disables external GitHub OTA update checks and external Cloudflare/Razorpay payment endpoints at compile time (`ENABLE_GITHUB_UPDATER = false`, `ENABLE_EXTERNAL_PAYMENT = false`).
- Performs zero license-server or update-server network requests. The only optional network request available is the strictly opt-in anonymous hardware compatibility check described in Section 5 (default OFF).

### B. GitHub Full Edition (`githubFull`)
When using the `githubFull` APK release, the App performs only the following user-protecting or user-initiated network calls:

1. **App Update Checks (`raw.githubusercontent.com`):** Checks static `update.json` metadata hosted on GitHub to notify you of newer signed APK releases. No device identifiers or personal data are transmitted beyond standard HTTPS request headers.
2. **30-Day Trial Anti-Tamper Sync (Cloudflare Workers):** Computes a one-way, non-reversible anonymous SHA-256 hash derived from `Settings.Secure.ANDROID_ID` and the package identifier (`com.rk.lavadashboard`) and posts only `{ "deviceHash": "<sha256>" }` to the Cloudflare Worker license API to preserve your 30-day free trial start date across reinstalls. Raw `ANDROID_ID`, device serial numbers, IMEI, and personal identity fields are never sent.
3. **One-Time Pro License Purchase & Recovery (Razorpay + Cloudflare Workers + Optional Resend Email):** If you choose to purchase a one-time Rs. 100 lifetime Pro license via Razorpay or reclaim a key inside the App (`CLAIM BY PAYMENT ID`), the submitted Razorpay Payment ID and checkout email address are stored in Cloudflare KV solely to verify payment validity, issue/reclaim your offline `LGTU1` ECDSA license key, and deliver your receipt key email. Offline license verification on your phone uses cryptographic `SHA256withECDSA` and requires no ongoing network tracking.

---

## 5. Optional Anonymous Hardware Compatibility Diagnostics (Opt-In Only)

- **Strictly Opt-In (Default OFF):** Game Turbo Ultra sends **zero** diagnostic telemetry unless you explicitly tap **"ALLOW ANONYMOUS DATA"** on the consent prompt or enable **"SHARE ANONYMOUS DIAGNOSTICS"** in Settings.
- **What Is Sent (Throttled to at most once every 7 days or on app update):**
  - App version, version code, distribution flavor, device manufacturer, device model, chip/SoC model, Android SDK version, `cpufreq` policy cluster count, and boolean capability flags (`cpuBigClusterReadable`, `shizukuActive`, `fpsMonitorOk`, `adpfSupported`, `blurSupported`, `batteryWattsReadable`).
  - Stored on our Cloudflare Worker strictly as aggregated per-model compatibility counters (`diag:model:<manufacturer>_<model>_api<sdk>`).
- **What Is Never Sent:** No `ANDROID_ID`, no hardware serials, no email addresses, no IP addresses saved in KV, no installed game/app lists, and no match history logs.
- **Revoke Anytime:** Toggle **"SHARE ANONYMOUS DIAGNOSTICS"** off at any time in **Settings -> About & Legal**.

---

## 6. Data Retention, Deletion & Contact

- **On-Device Data Removal:** You may delete all stored telemetry history, per-game profiles, settings, notes, and local license state at any time via **Android Settings > Apps > Game Turbo Ultra > Storage > Clear Data** or by uninstalling the App.
- **License Record Deletion & Privacy Requests (`githubFull`):** Because Game Turbo Ultra does not require user accounts, the only user-linked server-side records that may exist for the `githubFull` edition are anonymous trial hashes in Cloudflare KV or checkout Payment ID / email records for completed Razorpay purchases. To request inspection or erasure of a `githubFull` checkout email or trial hash record, open a request on our official GitHub support tracker:
  - **Official Support & Data Deletion Channel:** [https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues](https://github.com/MrRakib007rk/lava-game-turbo-ultra/issues)
  - Please include **only** your Razorpay Payment ID (for license lookup/removal) and do not post sensitive personal details publicly if avoidable; our team will verify ownership and purge the associated KV record promptly.

---

## 7. Changes to This Privacy Policy

We may update this Privacy Policy when new features or distribution channels are added. Updates will be published in this repository with a revised Effective Date.

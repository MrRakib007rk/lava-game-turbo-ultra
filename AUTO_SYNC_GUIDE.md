# 🔄 Lava Gaming Dashboard — Auto-Sync Setup & Guide

This project includes a complete, automated synchronization engine that keeps your **Google Drive Hub** (`LavaGamingDashboard - AI Project Hub`) permanently up-to-date with your latest code, architecture documentation, blueprints, and compiled APK builds.

---

## ⚡ How It Works

Google Drive files are updated **in-place** using the Drive revisions API (`gdrive mutate update`). This preserves file IDs, permanent sharing links, and permissions while uploading the new contents.

We have established **4 seamless ways** to keep your Drive synced:

---

## 1. 🛡️ Method 1: Continuous Background Daemon (Recommended for Live Coding)

Run the real-time background file watcher. Whenever you save a Java class, edit an XML layout, update a markdown doc, or compile an APK, the daemon detects the change, debounces for 2 seconds, and automatically syncs to Google Drive.

### To start it:
- **Windows (Double-click)**: Run **`Auto-Sync-Daemon.cmd`** in your project root.
- **Terminal**:
  ```powershell
  python watch_and_sync.py
  ```
Keep this terminal minimized while you develop. It uses virtually 0% CPU (periodic stat check every 3s).

---

## 2. 🔨 Method 2: Automatic Build Hook via Gradle (Build & Release Sync)

Whenever you build the app in Android Studio (or run `./gradlew assembleDebug` via terminal), Gradle automatically triggers `sync_to_drive.py` right after the APK finishes compiling.

### Configuration in `app/build.gradle`:
```groovy
tasks.register('syncToDrive', Exec) {
    description = 'Automatically syncs code and built APK to Google Drive'
    workingDir project.rootDir
    commandLine 'python', 'sync_to_drive.py'
    ignoreExitValue = true
}

afterEvaluate {
    tasks.named('assembleDebug').configure {
        finalizedBy 'syncToDrive'
    }
}
```

Whenever you run:
```powershell
./gradlew assembleDebug
```
The newly compiled `app-debug.apk` is automatically copied and updated on Google Drive as `app-debug-latest.apk` in both:
1. `07_Latest_Builds_and_APKs/app-debug-latest.apk`
2. Root folder `app-debug-latest.apk` (for instant 1-click mobile download)

---

## 3. 🌿 Method 3: Automatic Git Commit Hook

Every time you commit changes to Git, a post-commit hook automatically syncs the updated code and documentation.

### Configured at `.git/hooks/post-commit`:
```sh
#!/bin/sh
echo "[Auto-Sync] Changes committed. Syncing latest code and docs to Google Drive..."
python sync_to_drive.py &
```

Simply run your normal git commands:
```powershell
git add .
git commit -m "Your commit message"
```
The sync fires automatically in the background.

---

## 4. 🚀 Method 4: Manual 1-Click Sync Anytime

Whenever you want to trigger an immediate, on-demand synchronization:
- Double-click **`Sync-To-Drive.cmd`**
- Or run in terminal:
  ```powershell
  python sync_to_drive.py
  ```
To force-reupload everything even if timestamps match:
  ```powershell
  python sync_to_drive.py --force
  ```

---

## 📁 Where Your Updated Builds & Files Live

- **Root Google Drive Folder**: [Open Lava Gaming Dashboard on Google Drive](https://drive.google.com/drive/folders/1CRya9Z9CRguFYg_ZdxVHQ4hfweWGoeb1)
- **Latest Compiled APK**: `07_Latest_Builds_and_APKs/app-debug-latest.apk`
- **Clean Source Code ZIP**: `LavaGamingDashboard_SourceCode_Only.zip` (Rebuilt on every sync)
- **Master AI Progress Tracker**: `00_START_HERE_GEMINI_PROJECT_DOSSIER.md`

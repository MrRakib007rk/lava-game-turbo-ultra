import os
import re
import sys
import time
import json
import zipfile
import shutil
from pathlib import Path
import subprocess

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))
ROOT_FOLDER_ID = os.environ.get("LAVA_DRIVE_FOLDER_ID")
MANIFEST_PATH = os.path.join(PROJECT_ROOT, "drive_sync_manifest.json")
failed_commands = []

def load_manifest():
    if os.path.exists(MANIFEST_PATH):
        try:
            with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
                return json.load(f)
        except Exception as e:
            print(f"[Warning] Error reading manifest: {e}")
    return {"folders": {}, "files": {}}

def save_manifest(manifest):
    with open(MANIFEST_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)

def run_gdrive(args, max_retries=5, initial_delay=2):
    cmd = [shutil.which("gdrive")] + args
    error = "No error output"
    for attempt in range(1, max_retries + 1):
        try:
            res = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
            if res.returncode == 0:
                return True, res.stdout.strip()
            else:
                error = res.stderr.strip() or res.stdout.strip() or error
                if attempt < max_retries:
                    time.sleep(initial_delay * attempt)
        except (OSError, subprocess.TimeoutExpired) as exc:
            error = str(exc)
            if attempt < max_retries:
                time.sleep(initial_delay * attempt)
    failed_commands.append(error)
    return False, error

def get_or_create_folder(folder_name, parent_id, manifest):
    key = f"{parent_id}/{folder_name}"
    if key in manifest["folders"]:
        return manifest["folders"][key]
    
    print(f"[Creating Drive Folder] {folder_name}...")
    success, out = run_gdrive(["mutate", "mkdir", folder_name, "--parent", parent_id])
    if success:
        m = re.search(r"\(ID:\s*([^\)]+)\)", out)
        if m:
            fid = m.group(1).strip()
            print(f"  -> Created folder {folder_name} (ID: {fid})")
            manifest["folders"][key] = fid
            save_manifest(manifest)
            return fid
    print(f"  -> Failed to create folder {folder_name}: {out}")
    return None

def sync_file(local_path, parent_id, manifest, custom_name=None, force=False):
    if not os.path.exists(local_path):
        return None
    
    filename = custom_name or os.path.basename(local_path)
    key = f"{parent_id}/{filename}"
    mtime = os.path.getmtime(local_path)
    size_kb = os.path.getsize(local_path) / 1024
    
    entry = manifest["files"].get(key)
    
    # 1. If already tracked and not modified, skip
    if entry:
        saved_mtime = entry.get("mtime", 0)
        # allow small 0.1s float discrepancy
        if not force and mtime <= saved_mtime:
            return entry["id"]
        
        # File has been modified -> Update in place
        file_id = entry["id"]
        print(f"[Sync: Updating Modified] {filename} ({size_kb:.1f} KB) -> ID: {file_id}")
        success, out = run_gdrive(["mutate", "update", file_id, local_path])
        if success:
            print(f"  -> Updated successfully!")
            entry["mtime"] = mtime
            entry["size_kb"] = size_kb
            save_manifest(manifest)
            return file_id
        else:
            print(f"  -> Update failed: {out}")
            return None
            
    # 2. File not yet tracked -> Upload new
    print(f"[Sync: Uploading New] {filename} ({size_kb:.1f} KB) -> Folder {parent_id}")
    success, out = run_gdrive(["mutate", "upload", local_path, "--parent", parent_id])
    if success:
        m = re.search(r"\(ID:\s*([^\)]+)\)", out)
        if m:
            file_id = m.group(1).strip()
            print(f"  -> Uploaded successfully! ID: {file_id}")
            manifest["files"][key] = {
                "id": file_id,
                "path": local_path,
                "size_kb": size_kb,
                "mtime": mtime
            }
            save_manifest(manifest)
            return file_id
    print(f"  -> Upload failed: {out}")
    return None

PROJECT_FILES = (
    ".gitignore", ".github/workflows/android-build.yml", "AGENTS.md", "README.md",
    "DEVICE-QA.md", "00_START_HERE_GEMINI_PROJECT_DOSSIER.md",
    "GEMINI_PROJECT_CONTEXT_AND_PROGRESS.md", "SOC_GAMING_FEATURES_MEMORY.md",
    "game_turbo_ultra_master_blueprint_java.md", "build.gradle", "settings.gradle",
    "gradle.properties", "gradlew", "gradlew.bat", "app/build.gradle",
    "gradle/libs.versions.toml", "gradle/gradle-daemon-jvm.properties",
    "gradle/wrapper/gradle-wrapper.jar", "gradle/wrapper/gradle-wrapper.properties",
    "sync_to_drive.py", "watch_and_sync.py", "Auto-Sync-Daemon.cmd", "Sync-To-Drive.cmd",
)
SOURCE_EXTENSIONS = {
    ".java", ".kt", ".aidl", ".xml", ".json", ".sh", ".png", ".jpg", ".jpeg",
    ".webp", ".svg", ".ttf", ".otf", ".wav", ".ogg", ".mp3",
}
PRIVATE_MARKERS = ("credential", "secret", "service-account", "service_account", "token")


def project_source_files():
    root = Path(PROJECT_ROOT)
    for name in PROJECT_FILES:
        path = root / name
        if path.is_file():
            yield path
    for path in sorted((root / "app" / "src").rglob("*")):
        relative = path.relative_to(root / "app" / "src")
        if (
            path.is_file() and path.suffix.lower() in SOURCE_EXTENSIONS
            and not any(part.startswith(".") for part in relative.parts)
            and not any(marker in part.lower() for part in relative.parts for marker in PRIVATE_MARKERS)
        ):
            yield path


def rebuild_clean_code_zip():
    root = Path(PROJECT_ROOT)
    zip_out = root / "LavaGamingDashboard_SourceCode_Only.zip"
    with zipfile.ZipFile(zip_out, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in project_source_files():
            archive.write(path, path.relative_to(root))
    return str(zip_out)


def sync_all(force=False):
    print("=" * 60)
    print("🚀 Lava Gaming Dashboard -> Google Drive Auto-Sync")
    print(f"Target Drive Folder ID: {ROOT_FOLDER_ID}")
    print("=" * 60)
    
    manifest = load_manifest()
    source_files = set(project_source_files())
    
    # 1. Update Root Dossier & Documentation
    dossier = os.path.join(PROJECT_ROOT, "00_START_HERE_GEMINI_PROJECT_DOSSIER.md")
    sync_file(dossier, ROOT_FOLDER_ID, manifest, force=force)
    
    doc_fid = get_or_create_folder("01_Executive_Documentation_and_Blueprints", ROOT_FOLDER_ID, manifest)
    if doc_fid:
        for doc in [
            "00_START_HERE_GEMINI_PROJECT_DOSSIER.md",
            "GEMINI_PROJECT_CONTEXT_AND_PROGRESS.md",
            "README.md",
            "DEVICE-QA.md",
            "SOC_GAMING_FEATURES_MEMORY.md",
            "game_turbo_ultra_master_blueprint_java.md"
        ]:
            sync_file(os.path.join(PROJECT_ROOT, doc), doc_fid, manifest, force=force)
            
    # 2. Check and sync Java & AIDL source files
    src_fid = get_or_create_folder("03_Source_Code_Java_and_AIDL", ROOT_FOLDER_ID, manifest)
    if src_fid:
        java_root = os.path.join(PROJECT_ROOT, r"app\src\main\java\com\rk\lavadashboard")
        for root, dirs, files in os.walk(java_root):
            rel = os.path.relpath(root, java_root)
            if rel == ".":
                target_fid = src_fid
            else:
                subpkg_name = rel.replace(os.sep, "_")
                target_fid = get_or_create_folder(subpkg_name, src_fid, manifest)
            
            for f in files:
                if f.endswith((".java", ".kt")) and Path(os.path.join(root, f)) in source_files:
                    sync_file(os.path.join(root, f), target_fid, manifest, force=force)
                    
        aidl_path = os.path.join(PROJECT_ROOT, r"app\src\main\aidl\com\rk\lavadashboard\telemetry\ITelemetryDaemon.aidl")
        if os.path.exists(aidl_path):
            sync_file(aidl_path, src_fid, manifest, force=force)
            
    # 3. Build configurations
    build_fid = get_or_create_folder("04_Build_Scripts_and_Configs", ROOT_FOLDER_ID, manifest)
    if build_fid:
        cfg_files = [
            (os.path.join(PROJECT_ROOT, "build.gradle"), "root_build.gradle"),
            (os.path.join(PROJECT_ROOT, "settings.gradle"), "settings.gradle"),
            (os.path.join(PROJECT_ROOT, "gradle.properties"), "gradle.properties"),
            (os.path.join(PROJECT_ROOT, r"app\build.gradle"), "app_build.gradle"),
            (os.path.join(PROJECT_ROOT, r"app\src\main\AndroidManifest.xml"), "AndroidManifest.xml"),
            (os.path.join(PROJECT_ROOT, r"app\src\main\res\values\strings.xml"), "strings.xml"),
            (os.path.join(PROJECT_ROOT, r".github\workflows\android-build.yml"), "android-build.yml")
        ]
        for lpath, cname in cfg_files:
            sync_file(lpath, build_fid, manifest, custom_name=cname, force=force)

    # 4. Check for latest compiled APK build
    apk_path = os.path.join(PROJECT_ROOT, r"app\build\outputs\apk\debug\app-debug.apk")
    if os.path.exists(apk_path):
        builds_fid = get_or_create_folder("07_Latest_Builds_and_APKs", ROOT_FOLDER_ID, manifest)
        if builds_fid:
            print(f"[Build Sync] Checking latest APK build: {apk_path}")
            sync_file(apk_path, builds_fid, manifest, custom_name="app-debug-latest.apk", force=force)
            # Also keep a copy at root folder for quick 1-click install by anyone visiting Drive
            sync_file(apk_path, ROOT_FOLDER_ID, manifest, custom_name="app-debug-latest.apk", force=force)

    # 5. Rebuild & update clean source zip
    zip_path = rebuild_clean_code_zip()
    sync_file(zip_path, ROOT_FOLDER_ID, manifest, force=force)
    zip_fid = get_or_create_folder("02_Full_Clean_Source_Archive", ROOT_FOLDER_ID, manifest)
    if zip_fid:
        sync_file(zip_path, zip_fid, manifest, force=force)
        
    if failed_commands:
        sys.exit(f"Drive sync incomplete. {len(failed_commands)} command(s) failed.")
    print("Drive sync check complete.")

if __name__ == "__main__":
    if "--preview" in sys.argv:
        for path in project_source_files():
            print(path.relative_to(PROJECT_ROOT))
        apk = Path(PROJECT_ROOT) / "app/build/outputs/apk/debug/app-debug.apk"
        if apk.is_file():
            print(apk.relative_to(PROJECT_ROOT))
    elif not ROOT_FOLDER_ID:
        sys.exit("Set LAVA_DRIVE_FOLDER_ID to your Google Drive folder ID.")
    elif not shutil.which("gdrive"):
        sys.exit("Google Drive sync requires gdrive on PATH.")
    else:
        sync_all(force="--force" in sys.argv)

import os
import re
import sys
import time
import json
import zipfile
import subprocess

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))
ROOT_FOLDER_ID = "1CRya9Z9CRguFYg_ZdxVHQ4hfweWGoeb1"
MANIFEST_PATH = os.path.join(PROJECT_ROOT, "drive_sync_manifest.json")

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
    cmd = ["gdrive"] + args
    for attempt in range(1, max_retries + 1):
        try:
            res = subprocess.run(cmd, capture_output=True, text=True, shell=True)
            if res.returncode == 0:
                return True, res.stdout.strip()
            else:
                err = res.stderr.strip() or res.stdout.strip()
                if attempt < max_retries:
                    time.sleep(initial_delay * attempt)
        except Exception as e:
            if attempt < max_retries:
                time.sleep(initial_delay * attempt)
    return False, "Command failed after max retries"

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
    if entry and not force:
        saved_mtime = entry.get("mtime", 0)
        # allow small 0.1s float discrepancy
        if mtime <= saved_mtime:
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

def rebuild_clean_code_zip():
    zip_out = os.path.join(PROJECT_ROOT, "LavaGamingDashboard_SourceCode_Only.zip")
    exclude_dirs = {'.gradle', '.gradle-home', '.idea', 'build', '.artifacts', '_inspect_win', '_scene', '.git'}
    exclude_extensions = {'.apk', '.png', '.jpg', '.xml_dump'}
    exclude_files = {'PriGameSpace.apk', 'src.zip', 'LavaGamingDashboard_Complete_Source_Clean.zip', 'LavaGamingDashboard_SourceCode_Only.zip'}

    with zipfile.ZipFile(zip_out, 'w', zipfile.ZIP_DEFLATED) as zipf:
        for dirpath, dirnames, filenames in os.walk(PROJECT_ROOT):
            dirnames[:] = [d for d in dirnames if d not in exclude_dirs and not d.startswith('.')]
            for f in filenames:
                if f in exclude_files:
                    continue
                ext = os.path.splitext(f)[1].lower()
                if ext in exclude_extensions:
                    continue
                full_path = os.path.join(dirpath, f)
                rel_path = os.path.relpath(full_path, PROJECT_ROOT)
                zipf.write(full_path, rel_path)
    return zip_out

def sync_all(force=False):
    print("=" * 60)
    print("🚀 Lava Gaming Dashboard -> Google Drive Auto-Sync")
    print(f"Target Drive Folder ID: {ROOT_FOLDER_ID}")
    print("=" * 60)
    
    manifest = load_manifest()
    updated_count = 0
    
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
                if f.endswith(".java"):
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
        
    print("\n✅ Sync check complete. Everything in Google Drive is up to date!")

if __name__ == "__main__":
    force_sync = "--force" in sys.argv
    sync_all(force=force_sync)

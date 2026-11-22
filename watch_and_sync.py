import os
import sys
import time
import subprocess
from datetime import datetime

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))

WATCH_EXTENSIONS = {'.java', '.aidl', '.xml', '.gradle', '.properties', '.sh', '.py', '.md', '.apk'}
EXCLUDE_DIRS = {'.gradle', '.gradle-home', '.idea', '.git', '.artifacts', '_inspect_win', '_scene'}

def get_watched_files():
    files_map = {}
    
    # 1. Root files
    for f in os.listdir(PROJECT_ROOT):
        ext = os.path.splitext(f)[1].lower()
        if ext in WATCH_EXTENSIONS:
            full = os.path.join(PROJECT_ROOT, f)
            if os.path.isfile(full):
                files_map[full] = os.path.getmtime(full)
                
    # 2. app/src/main tree
    src_main = os.path.join(PROJECT_ROOT, r"app\src\main")
    if os.path.exists(src_main):
        for root, dirs, files in os.walk(src_main):
            dirs[:] = [d for d in dirs if d not in EXCLUDE_DIRS]
            for f in files:
                ext = os.path.splitext(f)[1].lower()
                if ext in WATCH_EXTENSIONS:
                    full = os.path.join(root, f)
                    try:
                        files_map[full] = os.path.getmtime(full)
                    except OSError:
                        pass
                        
    # 3. app/build.gradle
    app_bg = os.path.join(PROJECT_ROOT, r"app\build.gradle")
    if os.path.exists(app_bg):
        files_map[app_bg] = os.path.getmtime(app_bg)
        
    # 4. Built APK
    apk = os.path.join(PROJECT_ROOT, r"app\build\outputs\apk\debug\app-debug.apk")
    if os.path.exists(apk):
        try:
            files_map[apk] = os.path.getmtime(apk)
        except OSError:
            pass
            
    return files_map

def main():
    print("=" * 65)
    print("👀 Lava Gaming Dashboard — Continuous Google Drive Auto-Sync")
    print(f"Monitoring: {PROJECT_ROOT}")
    print("Press Ctrl+C to stop.")
    print("=" * 65)
    
    current_state = get_watched_files()
    print(f"[{datetime.now().strftime('%H:%M:%S')}] Initialized. Monitoring {len(current_state)} project files and build outputs.")
    
    sync_script = os.path.join(PROJECT_ROOT, "sync_to_drive.py")
    
    try:
        while True:
            time.sleep(3)
            new_state = get_watched_files()
            
            changes = []
            for path, mtime in new_state.items():
                if path not in current_state:
                    changes.append((path, "Created"))
                elif mtime > current_state[path]:
                    changes.append((path, "Modified"))
                    
            for path in current_state:
                if path not in new_state:
                    changes.append((path, "Deleted"))
                    
            if changes:
                now_str = datetime.now().strftime("%H:%M:%S")
                print(f"\n[{now_str}] ⚡ Detected {len(changes)} change(s):")
                for path, change_type in changes[:5]:
                    rel = os.path.relpath(path, PROJECT_ROOT)
                    print(f"   • {change_type}: {rel}")
                if len(changes) > 5:
                    print(f"   • ... and {len(changes) - 5} more")
                    
                # Debounce 2 seconds in case files are still writing/compiling
                print(f"[{now_str}] Debouncing 2s before syncing...")
                time.sleep(2)
                
                print(f"[{now_str}] 🚀 Triggering sync to Google Drive...")
                res = subprocess.run([sys.executable, sync_script], capture_output=False, text=True)
                
                # Update baseline
                current_state = get_watched_files()
                print(f"[{datetime.now().strftime('%H:%M:%S')}] ✅ Sync finished. Resuming watch.\n")
                
    except KeyboardInterrupt:
        print("\n[Stopped] Auto-sync daemon stopped.")

if __name__ == "__main__":
    main()

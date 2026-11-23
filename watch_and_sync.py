import os
import sys
import time
import subprocess
from datetime import datetime

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))

from sync_to_drive import project_source_files


def get_watched_files():
    paths = list(project_source_files())
    apk = os.path.join(PROJECT_ROOT, "app", "build", "outputs", "apk", "debug", "app-debug.apk")
    paths.append(apk)
    files = {}
    for path in paths:
        try:
            files[os.fspath(path)] = os.stat(path).st_mtime_ns
        except FileNotFoundError:
            continue
    return files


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
                elif mtime != current_state[path]:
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
                if res.returncode == 0:
                    current_state = new_state
                else:
                    print("Sync failed. Retrying after 30 seconds.")
                    time.sleep(30)
                print(f"[{datetime.now().strftime('%H:%M:%S')}] ✅ Sync finished. Resuming watch.\n")
                
    except KeyboardInterrupt:
        print("\n[Stopped] Auto-sync daemon stopped.")

if __name__ == "__main__":
    main()

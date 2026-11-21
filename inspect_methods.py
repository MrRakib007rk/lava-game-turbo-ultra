import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

for target in [b'MemoryClean', b'TurboList', b'SettingsUtil', b'GameSpaceService', b'SideView']:
    idx = 0
    found_strings = set()
    while True:
        idx = dex.find(target, idx)
        if idx == -1:
            break
        # Grab surrounding 300 bytes
        start = max(0, idx - 100)
        end = min(len(dex), idx + 300)
        chunk = dex[start:end]
        for s in re.findall(b'[\x20-\x7e]{4,}', chunk):
            found_strings.add(s.decode('ascii', errors='ignore'))
        idx += len(target)
    print(f"\n=== STRINGS NEAR {target.decode()} ===")
    for s in sorted(found_strings)[:30]:
        print(f"  {s}")

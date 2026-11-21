import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

patterns = [b'killBackgroundProcesses', b'forceStopPackage', b'setProcessLimit', b'clearApplicationUserData', b'perf', b'boost', b'governor']
for p in patterns:
    matches = [m.start() for m in re.finditer(p, dex)]
    print(f"Pattern {p.decode()}: {len(matches)} occurrences")
    for pos in matches[:5]:
        snippet = dex[max(0, pos-40):min(len(dex), pos+100)]
        strings = re.findall(b'[\x20-\x7e]{3,}', snippet)
        print("   Snippet:", ' | '.join(s.decode('ascii', errors='ignore') for s in strings))

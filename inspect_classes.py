import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

# Extract all ASCII/UTF-8 strings from the dex string table
strings = []
pos = 0
for m in re.finditer(b'[\x20-\x7e]{4,}', dex):
    s = m.group().decode('ascii', errors='ignore')
    if 'com/pri/gamespace' in s or 'Performance' in s or 'boost' in s.lower() or 'perf' in s.lower():
        strings.append(s)

print(f"Total matching references: {len(strings)}")
for s in sorted(set(strings))[:80]:
    print(f"  {s}")

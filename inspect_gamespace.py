import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    names = z.namelist()
    dex_files = [n for n in names if n.endswith('.dex')]
    lib_files = [n for n in names if n.startswith('lib/')]
    print(f"Total files in APK: {len(names)}")
    print(f"Dex files: {dex_files}")
    print(f"Native libs: {lib_files}")

    # Check strings in dex files for perf, cpu, gpu, mediatek, boost, thermal
    dex_strings = set()
    for dex in dex_files:
        content = z.read(dex)
        # Search ASCII strings of length >= 4
        matches = re.findall(b'[a-zA-Z0-9_.]{4,}', content)
        for m in matches:
            s = m.decode('ascii', errors='ignore')
            if any(k in s.lower() for k in ['perf', 'mediatek', 'boost', 'governor', 'powerhal', 'freq', 'fps', 'thermal', 'gamespace']):
                dex_strings.add(s)

print(f"\nFound {len(dex_strings)} interesting strings in Dex files:")
for s in sorted(dex_strings)[:50]:
    print(f"  {s}")

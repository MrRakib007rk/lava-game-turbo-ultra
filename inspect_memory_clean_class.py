import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

pos = dex.find(b'Lcom/pri/gamespace/util/MemoryCleanUtil;')
if pos != -1:
    chunk = dex[pos:pos+4000]
    strings = re.findall(b'[\x20-\x7e]{3,}', chunk)
    print("Strings in MemoryCleanUtil:")
    for s in strings[:40]:
        print("  ", s.decode('ascii', errors='ignore'))

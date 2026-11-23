import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

# Search around MemoryCleanUtil
idx = dex.find(b'MemoryCleanUtil')
if idx != -1:
    chunk = dex[max(0, idx-500):min(len(dex), idx+2000)]
    strings = re.findall(b'[\x20-\x7e]{4,}', chunk)
    for s in strings:
        print(s.decode('ascii', errors='ignore'))

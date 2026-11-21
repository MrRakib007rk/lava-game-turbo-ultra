import zipfile
import re

with zipfile.ZipFile('PriGameSpace.apk', 'r') as z:
    dex = z.read('classes.dex')

# Search for any string containing 'clean' or 'memory' or 'kill'
matches = re.findall(b'[a-zA-Z0-9_]{3,}(?:Clean|Memory|Kill|Task|Boost|Speed)[a-zA-Z0-9_]*', dex)
for m in sorted(set(matches)):
    print(m.decode())

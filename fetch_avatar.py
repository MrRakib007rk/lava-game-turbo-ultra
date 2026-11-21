import urllib.request
import re

url = "https://www.youtube.com/@RKgamerxtech"
req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)'})
try:
    with urllib.request.urlopen(req) as resp:
        html = resp.read().decode('utf-8', errors='ignore')

        # Look for og:image
        m = re.search(r'<meta property="og:image" content="([^"]+)"', html)
        if m:
            print(f"OG_IMAGE: {m.group(1)}")

        # Also look for avatar urls
        avatars = re.findall(r'(https://yt3\.googleusercontent\.com/[^"=]+)', html)
        if avatars:
            print("AVATARS:")
            for a in set(avatars):
                print(f"  {a}")
except Exception as e:
    print(f"Error: {e}")

import urllib.request
import os
import shutil

url = "https://yt3.googleusercontent.com/xQOHHdPV3nasWH8K02f15tXO6f5ibEcl1qXwgxoQRkqG74H0Hqhpa90rgPCYvzPUh_EuccIakA=s900-c-k-c0x00ffffff-no-rj"

res_dir = r"C:\Users\Rakib_RK007\Downloads\LavaGamingDashboard\LavaGamingDashboard\app\src\main\res"
drawable_dir = os.path.join(res_dir, "drawable")
os.makedirs(drawable_dir, exist_ok=True)

logo_path = os.path.join(drawable_dir, "ic_launcher.png")
logo_app_path = os.path.join(drawable_dir, "app_logo.png")

print(f"Downloading YouTube channel logo from {url}...")
req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
with urllib.request.urlopen(req) as response, open(logo_path, 'wb') as out_file:
    shutil.copyfileobj(response, out_file)

shutil.copyfile(logo_path, logo_app_path)

print(f"Saved logo to {logo_path} (size: {os.path.getsize(logo_path)} bytes)")

# Also populate mipmap densities
densities = ["mipmap-mdpi", "mipmap-hdpi", "mipmap-xhdpi", "mipmap-xxhdpi", "mipmap-xxxhdpi"]
for d in densities:
    target_dir = os.path.join(res_dir, d)
    os.makedirs(target_dir, exist_ok=True)
    shutil.copyfile(logo_path, os.path.join(target_dir, "ic_launcher.png"))
    shutil.copyfile(logo_path, os.path.join(target_dir, "ic_launcher_round.png"))

print("Populated mipmaps successfully.")

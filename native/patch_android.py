#!/usr/bin/env python3
"""Run after `npx cap add android`. Adds the folder-access plugin, permissions, stable signing key and icons."""
import os, re, shutil, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
AND = os.path.join(ROOT, "android")
APP = os.path.join(AND, "app")
SRC = os.path.join(APP, "src", "main")
PKG_DIR = os.path.join(SRC, "java", "com", "jto", "onmnotes")
RES = os.path.join(SRC, "res")
NATIVE = os.path.join(ROOT, "native")

def read(p):
    with open(p, encoding="utf-8") as f: return f.read()
def write(p, s):
    with open(p, "w", encoding="utf-8") as f: f.write(s)

# 1. Java sources ---------------------------------------------------------
os.makedirs(PKG_DIR, exist_ok=True)
for n in ("SafFsPlugin.java", "MainActivity.java"):
    shutil.copy(os.path.join(NATIVE, n), os.path.join(PKG_DIR, n))
# remove a MainActivity generated elsewhere (different package) so only ours remains
for dp, _, fs in os.walk(os.path.join(SRC, "java")):
    for f in fs:
        p = os.path.join(dp, f)
        if f == "MainActivity.java" and os.path.abspath(dp) != os.path.abspath(PKG_DIR):
            os.remove(p)

# 2. Manifest -------------------------------------------------------------
mp = os.path.join(SRC, "AndroidManifest.xml")
m = read(mp)
perms = ["android.permission.POST_NOTIFICATIONS", "android.permission.SCHEDULE_EXACT_ALARM",
         "android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.VIBRATE"]
add = "".join('\n    <uses-permission android:name="%s" />' % p for p in perms if p not in m)
m = m.replace("</manifest>", add.lstrip("\n") + "\n</manifest>") if add else m
if "windowSoftInputMode" not in m:
    m = m.replace("<activity", '<activity\n            android:windowSoftInputMode="adjustResize"', 1)
write(mp, m)

# 3. Gradle: stable signing key + version ----------------------------------
gp = os.path.join(APP, "build.gradle")
g = read(gp)
if "jto-signing" not in g:
    block = '''
    // jto-signing: the same key on every build, so a new APK installs over the old one
    signingConfigs {
        debug {
            storeFile file("../../native/debug.keystore")
            storePassword "android"
            keyAlias "androiddebugkey"
            keyPassword "android"
            storeType "pkcs12"
        }
    }
'''
    g = re.sub(r"(\nandroid\s*\{)", lambda mo: mo.group(1) + block, g, count=1)
run = os.environ.get("GITHUB_RUN_NUMBER", "1")
g = re.sub(r"versionCode\s+\d+", "versionCode " + run, g, count=1)
g = re.sub(r'versionName\s+"[^"]*"', 'versionName "1.0.' + run + '"', g, count=1)
write(gp, g)

# 4. Notification icon ----------------------------------------------------
os.makedirs(os.path.join(RES, "drawable"), exist_ok=True)
shutil.copy(os.path.join(NATIVE, "ic_stat_notes.xml"), os.path.join(RES, "drawable", "ic_stat_notes.xml"))

# 5. Launcher icons -------------------------------------------------------
try:
    from PIL import Image, ImageDraw
except ImportError:
    print("Pillow missing, keeping default icons"); sys.exit(0)

TEAL = (14, 124, 134, 255)
def page(size, with_bg, shape):
    S = size * 4
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    if with_bg:
        if shape == "round": d.ellipse([0, 0, S - 1, S - 1], fill=TEAL)
        else: d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * .22), fill=TEAL)
    k = .62 if not with_bg else .56   # keep artwork inside the adaptive-icon safe zone
    w, h = S * k * .78, S * k
    x0, y0 = (S - w) / 2, (S - h) / 2
    fold = w * .3
    d.polygon([(x0, y0), (x0 + w - fold, y0), (x0 + w, y0 + fold), (x0 + w, y0 + h), (x0, y0 + h)], fill=(255, 255, 255, 255))
    d.polygon([(x0 + w - fold, y0), (x0 + w, y0 + fold), (x0 + w - fold, y0 + fold)], fill=(190, 226, 229, 255))
    lw = w * .56
    for i, f in enumerate((.50, .64, .78)):
        ly = y0 + h * f
        d.rounded_rectangle([x0 + w * .17, ly, x0 + w * .17 + (lw if i < 2 else lw * .6), ly + h * .045], radius=int(h * .02), fill=TEAL)
    return im.resize((size, size), Image.LANCZOS)

legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
fore = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
for dens in legacy:
    d = os.path.join(RES, "mipmap-" + dens)
    os.makedirs(d, exist_ok=True)
    page(legacy[dens], True, "square").save(os.path.join(d, "ic_launcher.png"))
    page(legacy[dens], True, "round").save(os.path.join(d, "ic_launcher_round.png"))
    page(fore[dens], False, "square").save(os.path.join(d, "ic_launcher_foreground.png"))
bg = os.path.join(RES, "values", "ic_launcher_background.xml")
os.makedirs(os.path.dirname(bg), exist_ok=True)
write(bg, '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#0E7C86</color>\n</resources>\n')
print("Android project patched")

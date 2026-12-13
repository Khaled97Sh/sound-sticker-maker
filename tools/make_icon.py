#!/usr/bin/env python3
"""Builds the Sound Stickers app icon from one vector description.

Concept: a white speech-bubble sticker on midnight blue. Inside it a bold
monogram K (first letter of the owner's name, Khaled) is the hero, and two
ember sound waves leave its open side.

Outputs (all derived from the same shapes, so every size matches):
  ios/SoundStickers/Assets.xcassets/AppIcon.appiconset/icon.png   1024x1024, opaque, square corners
  ios/SoundStickers/Assets.xcassets/BrandMark.imageset/mark.png  in-app logo, rounded
  android/app/src/main/res/drawable/ic_launcher_bg.xml            adaptive background
  android/app/src/main/res/drawable/ic_launcher_fg.xml            adaptive foreground
  android/app/src/main/res/drawable/ic_launcher_mono.xml          themed-icon layer
  android/app/src/main/res/drawable/ic_brand_mark.xml             in-app logo

Run:  python3 tools/make_icon.py        (needs Pillow)
"""
import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
INDIGO_TOP, INDIGO_BOT = "#2A46B0", "#0C1648"
WHITE, INK, CORAL = "#FFFFFF", "#101B4D", "#FF7A3D"

# ---- shapes in a 100x100 design space -------------------------------------------------
BUBBLE = "M32,14 H68 A16,16 0 0 1 84,30 V54 A16,16 0 0 1 68,70 H48 L34,84 V70 H32 A16,16 0 0 1 16,54 V30 A16,16 0 0 1 32,14 Z"
# The monogram K (first letter of Khaled), drawn as three round-capped strokes; waves leave its open side.
K_STROKES = ["M30,27 V57", "M50,27 L30,42.5", "M38,39 L51,57"]
K_W = 8
WAVES = [("M62.1,35.9 A8,8 0 0 1 62.1,48.1", 4.2), ("M66.6,30.5 A15,15 0 0 1 66.6,53.5", 4.2)]


def flatten(d, steps=24):
    """Tiny SVG path parser (M L H V C A Z, absolute) -> list of polylines."""
    import re
    toks = re.findall(r"[MLHVCAZ]|-?\d+\.?\d*", d)
    i, out, cur, start = 0, [], [], (0, 0)
    x = y = 0.0
    def num():
        nonlocal i
        v = float(toks[i]); i += 1; return v
    while i < len(toks):
        c = toks[i]; i += 1
        if c == "M":
            if cur: out.append(cur)
            x, y = num(), num(); cur = [(x, y)]; start = (x, y)
        elif c == "L": x, y = num(), num(); cur.append((x, y))
        elif c == "H": x = num(); cur.append((x, y))
        elif c == "V": y = num(); cur.append((x, y))
        elif c == "C":
            x1, y1, x2, y2, x3, y3 = [num() for _ in range(6)]
            for k in range(1, steps + 1):
                t = k / steps; u = 1 - t
                cur.append((u**3*x + 3*u*u*t*x1 + 3*u*t*t*x2 + t**3*x3, u**3*y + 3*u*u*t*y1 + 3*u*t*t*y2 + t**3*y3 if False else u**3*y + 3*u*u*t*y1 + 3*u*t*t*y2 + t**3*y3))
            x, y = x3, y3
        elif c == "A":
            rx, ry, rot, large, sweep, x2, y2 = [num() for _ in range(7)]
            cur += arc(x, y, rx, large, sweep, x2, y2, steps); x, y = x2, y2
        elif c == "Z":
            cur.append(start); x, y = start
    if cur: out.append(cur)
    return out


def arc(x1, y1, r, large, sweep, x2, y2, steps):
    dx, dy = (x1 - x2) / 2, (y1 - y2) / 2
    d2 = dx*dx + dy*dy
    r = max(r, math.sqrt(d2))
    k = math.sqrt(max(0, (r*r - d2) / d2)) if d2 else 0
    if large == sweep: k = -k
    cx = (x1 + x2) / 2 + k * dy
    cy = (y1 + y2) / 2 - k * dx
    a1 = math.atan2(y1 - cy, x1 - cx); a2 = math.atan2(y2 - cy, x2 - cx)
    if sweep and a2 < a1: a2 += 2*math.pi
    if not sweep and a2 > a1: a2 -= 2*math.pi
    return [(cx + r*math.cos(a1 + (a2-a1)*k_/steps), cy + r*math.sin(a1 + (a2-a1)*k_/steps)) for k_ in range(1, steps + 1)]


def rgb(h): h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))


def render(size, rounded=False, ss=4):
    S = size * ss; k = S / 100
    img = Image.new("RGB", (S, S))
    top, bot = rgb(INDIGO_TOP), rgb(INDIGO_BOT)
    grad = Image.linear_gradient("L").resize((S, S))
    img = Image.composite(Image.new("RGB", (S, S), bot), Image.new("RGB", (S, S), top), grad)
    dr = ImageDraw.Draw(img)
    P = lambda pts: [(px*k, py*k) for px, py in pts]
    for poly in flatten(BUBBLE): dr.polygon(P(poly), fill=rgb(WHITE))
    def stroke(d, w, col):
        r = w * k / 2
        for line in flatten(d):
            pts = P(line)
            for (ax, ay), (bx, by) in zip(pts, pts[1:]):
                L = math.hypot(bx-ax, by-ay)
                if L == 0: continue
                nx, ny = -(by-ay)/L*r, (bx-ax)/L*r
                dr.polygon([(ax+nx, ay+ny), (bx+nx, by+ny), (bx-nx, by-ny), (ax-nx, ay-ny)], fill=rgb(col))
            for (px, py) in pts:
                dr.ellipse((px-r, py-r, px+r, py+r), fill=rgb(col))
    for d in K_STROKES: stroke(d, K_W, INK)
    for d, w in WAVES: stroke(d, w, CORAL)
    img = img.resize((size, size), Image.LANCZOS)
    if rounded:
        m = Image.new("L", (size*ss, size*ss), 0)
        ImageDraw.Draw(m).rounded_rectangle((0, 0, size*ss-1, size*ss-1), radius=int(size*ss*0.225), fill=255)
        img = img.convert("RGBA"); img.putalpha(m.resize((size, size), Image.LANCZOS))
    return img


# ---- Android vectors ----------------------------------------------------------------------
def xml_grad_bg():
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="100" android:viewportHeight="100">
    <path android:pathData="M0,0h100v100h-100z">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="50" android:startY="0" android:endX="50" android:endY="100"
                android:startColor="{INDIGO_TOP}" android:endColor="{INDIGO_BOT}" android:type="linear" />
        </aapt:attr>
    </path>
</vector>
'''


def shapes_xml(ink, wave, bubble_fill=WHITE, bubble_stroke=None):
    b = (f'<path android:fillColor="{bubble_fill}" android:pathData="{BUBBLE}" />' if bubble_fill
         else f'<path android:strokeColor="{bubble_stroke}" android:strokeWidth="4.6" android:strokeLineJoin="round" android:pathData="{BUBBLE}" />')
    s = [b]
    for d in K_STROKES:
        s.append(f'<path android:strokeColor="{ink}" android:strokeWidth="{K_W}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}" />')
    for d, w in WAVES:
        s.append(f'<path android:strokeColor="{wave}" android:strokeWidth="{w}" android:strokeLineCap="round" android:pathData="{d}" />')
    return "\n        ".join(s)


def xml_fg(scale=0.84):
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="100" android:viewportHeight="100">
    <group android:pivotX="50" android:pivotY="50" android:scaleX="{scale}" android:scaleY="{scale}">
        {shapes_xml(INK, CORAL)}
    </group>
</vector>
'''


def xml_mono(scale=0.84):
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="100" android:viewportHeight="100">
    <group android:pivotX="50" android:pivotY="50" android:scaleX="{scale}" android:scaleY="{scale}">
        {shapes_xml("#FF000000", "#FF000000", bubble_fill=None, bubble_stroke="#FF000000")}
    </group>
</vector>
'''


def xml_mark():
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="40dp" android:height="40dp" android:viewportWidth="100" android:viewportHeight="100">
    <path android:pathData="M22,0h56a22,22 0 0 1 22,22v56a22,22 0 0 1 -22,22h-56a22,22 0 0 1 -22,-22v-56a22,22 0 0 1 22,-22z">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="50" android:startY="0" android:endX="50" android:endY="100"
                android:startColor="{INDIGO_TOP}" android:endColor="{INDIGO_BOT}" android:type="linear" />
        </aapt:attr>
    </path>
    <group android:pivotX="50" android:pivotY="50" android:scaleX="0.8" android:scaleY="0.8">
        {shapes_xml(INK, CORAL)}
    </group>
</vector>
'''


def main():
    ios = ROOT / "ios/SoundStickers/Assets.xcassets"
    (ios / "AppIcon.appiconset").mkdir(parents=True, exist_ok=True)
    (ios / "BrandMark.imageset").mkdir(parents=True, exist_ok=True)
    render(1024).convert("RGB").save(ios / "AppIcon.appiconset/icon.png")   # opaque, no alpha, square
    render(256, rounded=True).save(ios / "BrandMark.imageset/mark.png")
    d = ROOT / "android/app/src/main/res/drawable"
    (d / "ic_launcher_bg.xml").write_text(xml_grad_bg())
    (d / "ic_launcher_fg.xml").write_text(xml_fg())
    (d / "ic_launcher_mono.xml").write_text(xml_mono())
    (d / "ic_brand_mark.xml").write_text(xml_mark())
    print("icon files written")


if __name__ == "__main__":
    main()

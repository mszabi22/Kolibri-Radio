#!/usr/bin/env python3
"""Az android.Radio ikon generátora: ugyanabból a geometriából készül az Android vektor, az SVG és a PNG.
Motívum: URH-skála ráhangoló tűvel, fölötte adáshullámok."""
import math
from PIL import Image, ImageDraw

NIGHT, LIGHT, AMBER = "#101B33", "#E8ECF4", "#FFB000"

# --- geometria (108x108-as adaptív ikon vászon, biztonsági zóna: 21..87) ---
DOT = (54.0, 47.0)
WAVES = [(9.0, 2.6), (16.5, 2.6), (24.0, 2.6)]   # (sugár, vonalvastagság)
WAVE_RANGES = [(-38, 38), (142, 218)]               # jobb és bal oldali ívek (fok)
BASE_Y, X0, X1 = 74.0, 30.0, 78.0
NEEDLE_X = 62.0

def pt(r, deg, c=DOT):
    a = math.radians(deg)
    return c[0] + r * math.cos(a), c[1] - r * math.sin(a)

def f(v): return f"{v:.2f}".rstrip("0").rstrip(".")

ticks = []
x, i = X0, 0
while x <= X1 + 0.01:
    major = i % 3 == 0
    ticks.append((x, BASE_Y, x, BASE_Y - (8 if major else 4.5), major))
    x += 4; i += 1

def wave_path(r):
    out = []
    for a0, a1 in WAVE_RANGES:
        (x1, y1), (x2, y2) = pt(r, a0), pt(r, a1)
        out.append(f"M{f(x1)},{f(y1)} A{r:g},{r:g} 0 0 0 {f(x2)},{f(y2)}")
    return " ".join(out)

def path_ticks(major):
    return " ".join(f"M{f(a)},{f(b)} L{f(c)},{f(d)}" for a, b, c, d, m in ticks if m == major)

base = f"M{f(X0)},{f(BASE_Y)} L{f(X1)},{f(BASE_Y)}"
needle = f"M{f(NEEDLE_X)},{f(BASE_Y-13)} L{f(NEEDLE_X)},{f(BASE_Y+7)}"
dot = f"M{f(DOT[0]-3.8)},{f(DOT[1])} a3.8,3.8 0 1,0 7.6,0 a3.8,3.8 0 1,0 -7.6,0"

def vec(c, size="108dp", extra=""):
    p = lambda d, col, w: (f'    <path android:pathData="{d}" android:strokeColor="{col}" android:strokeWidth="{w}" '
                           f'android:strokeLineCap="round" android:fillColor="#00000000"/>\n')
    body = "".join(p(wave_path(r), c["wave"], w) for r, w in WAVES)
    body += p(path_ticks(False), c["tick"], 1.8) + p(path_ticks(True), c["tick"], 2.8)
    body += p(base, c["tick"], 2.2) + p(needle, c["needle"], 3.6)
    body += f'    <path android:pathData="{dot}" android:fillColor="{c["wave"]}"/>\n'
    return (f'<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size}" android:height="{size}"{extra}\n    android:viewportWidth="108" android:viewportHeight="108">\n{body}</vector>\n')

R = "app/src/main/res/"
open(R + "drawable/ic_launcher_foreground.xml", "w").write(vec({"wave": AMBER, "tick": LIGHT, "needle": AMBER}))
mono = {"wave": "#000000", "tick": "#000000", "needle": "#000000"}
open(R + "drawable/ic_launcher_monochrome.xml", "w").write(vec(mono))
wht = {"wave": "#FFFFFF", "tick": "#FFFFFF", "needle": "#FFFFFF"}
open(R + "drawable/ic_notification.xml", "w").write(vec(wht, size="24dp"))
adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>
</adaptive-icon>
'''
for n in ("ic_launcher", "ic_launcher_round"):
    open(R + f"mipmap-anydpi-v26/{n}.xml", "w").write(adaptive)

# --- SVG ---
st = lambda w, c: f'stroke="{c}" stroke-width="{w}" stroke-linecap="round" fill="none"'
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">
  <rect width="108" height="108" rx="24" fill="{NIGHT}"/>
''' + "".join(f'  <path d="{wave_path(r)}" {st(w, AMBER)}/>\n' for r, w in WAVES) + f'''  <path d="{path_ticks(False)}" {st(1.8, LIGHT)}/>
  <path d="{path_ticks(True)}" {st(2.8, LIGHT)}/>
  <path d="{base}" {st(2.2, LIGHT)}/>
  <path d="{needle}" {st(3.6, AMBER)}/>
  <circle cx="{DOT[0]}" cy="{DOT[1]}" r="3.8" fill="{AMBER}"/>
</svg>
'''
open("assets/icon.svg", "w").write(svg)

# --- PNG (512 px, 4x szupermintavétel) ---
S = 4; N = 512 * S; k = N / 108
img = Image.new("RGBA", (N, N), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
d.rounded_rectangle([0, 0, N - 1, N - 1], radius=24 * k, fill=NIGHT)
def line(p1, p2, w, col):
    d.line([p1[0]*k, p1[1]*k, p2[0]*k, p2[1]*k], fill=col, width=int(w*k))
    r = w * k / 2
    for p in (p1, p2): d.ellipse([p[0]*k-r, p[1]*k-r, p[0]*k+r, p[1]*k+r], fill=col)
for r, w in WAVES:
    for a0, a1 in WAVE_RANGES:
        n = 60; pts = [pt(r, a0 + (a1 - a0) * i / n) for i in range(n + 1)]
        for a, b in zip(pts, pts[1:]): line(a, b, w, AMBER)
for x1, y1, x2, y2, m in ticks: line((x1, y1), (x2, y2), 2.8 if m else 1.8, LIGHT)
line((X0, BASE_Y), (X1, BASE_Y), 2.2, LIGHT)
line((NEEDLE_X, BASE_Y - 13), (NEEDLE_X, BASE_Y + 7), 3.6, AMBER)
r = 3.8 * k; d.ellipse([DOT[0]*k-r, DOT[1]*k-r, DOT[0]*k+r, DOT[1]*k+r], fill=AMBER)
img = img.resize((512, 512), Image.LANCZOS)
img.save("assets/icon.png"); img.save("desktop/icon.png")
print("ikon kész")

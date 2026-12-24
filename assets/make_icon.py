#!/usr/bin/env python3
"""Kolibri Rádió ikon: fülhallgatós kolibri. Egyetlen geometriából készül az Android vektor, az SVG és a PNG.
A rajz 108x108-as vásznon készül (az adaptív ikon biztonsági zónája: 21..87)."""
import math, cairosvg
from PIL import Image

NAVY = "#101B33"

def circle(cx, cy, r):
    return f"M{cx-r:g},{cy:g} a{r:g},{r:g} 0 1,0 {2*r:g},0 a{r:g},{r:g} 0 1,0 {-2*r:g},0 Z"

# (leírás, d, kitöltés | None, vonal | None, vonalvastagság, alfa, mono)   mono=False -> a monokróm változatból kimarad
S = []
def fill(d, color, alpha=1.0, mono=True, ma=None): S.append(dict(d=d, fill=color, stroke=None, sw=0, alpha=alpha, mono=mono, ma=ma))
def line(d, color, sw, alpha=1.0, mono=True, ma=None): S.append(dict(d=d, fill=None, stroke=color, sw=sw, alpha=alpha, mono=mono, ma=ma))

# --- távolabbi szárny (hátul, halványabb) ---
fill("M52,46 C50,34 54,22 64,12 C68,24 66,36 60,45 Z", "#4CC9F0", 0.55, ma=0.30)
# --- farok ---
fill("M38,62 C29,67 22,74 18,83 C22,85 26,83 28,80 C28,85 32,88 35,87 C36,81 42,75 47,68 Z", "#0E7C7B", ma=0.55)
fill("M38,62 C31,68 27,73 25,79 C30,76 37,71 44,66 Z", "#139C93", 0.9, mono=False)
# --- test (hát) ---
fill("M58,34 C46,36 37,48 34,62 C40,72 52,72 62,64 C69,57 71,50 70,44 Z", "#18B394", ma=0.55)
# --- has / mell (világos) ---
fill("M40,66 C48,73 60,70 67,59 C64,65 56,68 49,68 C45,68 42,67 40,66 Z", "#C9F2E3", 0.95, mono=False)
# --- fej ---
fill(circle(63, 43, 11), "#2BD4A8", ma=0.55)
# --- torok (rubin-borostyán) ---
fill("M71,47 C75,48 74,53 70,57 C67,60 63,60 61,58 C66,56 69,52 71,47 Z", "#FF6B35", ma=0.9)
fill("M71,49 C73,51 72,54 69,56.5 C69,53.5 70.5,51 71,49 Z", "#FFB000", 0.9, mono=False)
# --- csőr ---
fill("M73,40.5 L92,35.6 L73,44 Z", "#D6DEEB")
# --- közelebbi szárny (előtte, világos) ---
fill("M54,50 C44,40 36,28 26,18 C38,15 53,22 62,36 C62,42 58,47 54,50 Z", "#8FE9F7", 0.95, ma=0.40)
line("M52,46 C46,38 40,30 32,22", "#E9FCFF", 1.0, 0.8, mono=False)
line("M56,44 C52,37 47,30 42,25", "#E9FCFF", 0.9, 0.6, mono=False)
# --- szem ---
fill(circle(67.5, 40.5, 3.0), "#FFFFFF", mono=False)
fill(circle(68.1, 40.7, 1.7), "#0B1020", mono=False)
fill(circle(68.7, 40.1, 0.55), "#FFFFFF", mono=False)

# --- fülhallgató: pánt + fülkagyló ---
line("M52,41 C50,27 71,25 75,38", "#FFD166", 3.2)
fill(circle(57, 46, 8.6), "#FFB000")
fill(circle(57, 46, 5.6), NAVY, 0.88, mono=False)
fill(circle(57, 46, 3.0), "#FFB000", 0.95, mono=False)
line("M50.6,42.4 C52,39.6 55,38.4 57.8,38.4", "#FFFFFF", 1.4, 0.75, mono=False)

# --- hangjegyek ---
def note(x, y, color, s=1.0):
    fill(circle(x, y, 2.6 * s), color)
    line(f"M{x+2.5*s:g},{y:g} L{x+2.5*s:g},{y-11*s:g}", color, 1.7 * s)
    line(f"M{x+2.5*s:g},{y-11*s:g} C{x+5.8*s:g},{y-10*s:g} {x+7.5*s:g},{y-7.5*s:g} {x+6.2*s:g},{y-4.6*s:g}", color, 1.7 * s)
note(74, 20, "#FFFFFF", 0.9)
note(85, 27, "#FFB000", 0.72)

def svg_body(mono=None, glow=False):
    out = []
    for sh in S:
        if mono and not sh["mono"]: continue
        col = mono or (sh["fill"] or sh["stroke"])
        al = sh["ma"] if (mono and sh.get("ma") is not None) else sh["alpha"]
        a = "" if al == 1 else f' opacity="{al}"'
        if sh["fill"]:
            out.append(f'  <path d="{sh["d"]}" fill="{col}"{a}/>')
        else:
            out.append(f'  <path d="{sh["d"]}" fill="none" stroke="{col}" stroke-width="{sh["sw"]}" stroke-linecap="round" stroke-linejoin="round"{a}/>')
    return "\n".join(out)

def full_svg(size=512, rounded=True):
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108">
  <defs><radialGradient id="g" cx="50%" cy="46%" r="62%"><stop offset="0" stop-color="#27407A"/><stop offset="1" stop-color="{NAVY}"/></radialGradient></defs>
  <rect width="108" height="108" rx="{24 if rounded else 0}" fill="url(#g)"/>
{svg_body()}
</svg>
'''

# ---- Android vektorok ----
def vec(mono=None, size="108dp", vp=(108, 108), shift=(0, 0), scale=1.0):
    parts = []
    for sh in S:
        if mono and not sh["mono"]: continue
        col = (mono or (sh["fill"] or sh["stroke"])).upper()
        al = sh["ma"] if (mono and sh.get("ma") is not None) else sh["alpha"]
        if sh["fill"]:
            parts.append(f'        <path android:pathData="{sh["d"]}" android:fillColor="{col}"' + ("" if al == 1 else f' android:fillAlpha="{al}"') + "/>")
        else:
            parts.append(f'        <path android:pathData="{sh["d"]}" android:fillColor="#00000000" android:strokeColor="{col}" android:strokeWidth="{sh["sw"]}" android:strokeLineCap="round" android:strokeLineJoin="round"' + ("" if al == 1 else f' android:strokeAlpha="{al}"') + "/>")
    body = "\n".join(parts)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}" android:height="{size}"
    android:viewportWidth="{vp[0]}" android:viewportHeight="{vp[1]}">
    <group android:translateX="{shift[0]}" android:translateY="{shift[1]}" android:scaleX="{scale}" android:scaleY="{scale}" android:pivotX="54" android:pivotY="54">
{body}
    </group>
</vector>
'''

if __name__ == "__main__":
    R = "app/src/main/res/"
    open(R + "drawable/ic_launcher_foreground.xml", "w").write(vec(shift=(1.5, 3), scale=0.76))
    open(R + "drawable/ic_launcher_monochrome.xml", "w").write(vec(mono="#000000", shift=(1.5, 3), scale=0.76))
    # értesítési ikon: a rajz tartalmára vágva (14..92), fehér
    open(R + "drawable/ic_notification.xml", "w").write(vec(mono="#FFFFFF", size="24dp", vp=(80, 80), shift=(-12, -11)))
    open("assets/icon.svg", "w").write(full_svg())
    for out in ("assets/icon.png", "desktop/icon.png"):
        cairosvg.svg2png(bytestring=full_svg().encode(), write_to=out, output_width=512, output_height=512)
    # előnézet adaptív (kör) maszkkal és nagyban
    cairosvg.svg2png(bytestring=full_svg(1024).encode(), write_to="/tmp/icon_big.png", output_width=1024, output_height=1024)
    # adaptív ikon előnézete (kör alakú maszk, 72dp látható rész) – csak ellenőrzéshez
    fg = "".join(f for f in [""])
    prev = f'''<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">
  <defs><clipPath id="c"><circle cx="54" cy="54" r="36"/></clipPath></defs>
  <rect width="108" height="108" fill="#101B33"/>
  <g clip-path="url(#c)"><g transform="translate(1.5 3) translate(54 54) scale(0.76) translate(-54 -54)">{svg_body()}</g></g>
  <circle cx="54" cy="54" r="36" fill="none" stroke="#fff" stroke-opacity=".25" stroke-width=".4"/>
  <circle cx="54" cy="54" r="33" fill="none" stroke="#fff" stroke-opacity=".25" stroke-width=".4" stroke-dasharray="1.5 1.5"/>
</svg>'''
    cairosvg.svg2png(bytestring=prev.encode(), write_to="/tmp/icon_adaptive.png")
    mono = f'''<svg xmlns="http://www.w3.org/2000/svg" width="320" height="320" viewBox="0 0 108 108"><rect width="108" height="108" fill="#888"/>{svg_body(mono="#000000")}</svg>'''
    cairosvg.svg2png(bytestring=mono.encode(), write_to="/tmp/icon_mono.png")
    print("ikon kész:", len(S), "forma")

#!/usr/bin/env python3
"""Writes the Lucide icons and the logo as Android vector drawables (app/src/main/res/drawable).

    python3 tools/make_icons.py

The icons come from lucide-react (../guru-web/node_modules, or the path given), the logo from ../quran-web/app/lib/logo.json.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LUCIDE = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "guru-web/node_modules/lucide-react"
LOGO = json.loads((ROOT.parent / "quran-web/app/lib/logo.json").read_text())
OUT = ROOT / "app/src/main/res/drawable"
ICONS = ["search", "sun", "moon", "copy", "x", "play", "pause", "share", "image", "arrow-left", "chevron-left", "chevron-right", "chevron-up",
         "chevron-down", "layout-grid", "book-open", "clock", "map-pin", "loader-circle", "refresh-cw"]
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/make_icons.py: do not edit. -->\n'
OPEN = '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    '


def shape(tag: str, a: dict) -> str:
    n = {k: float(v) for k, v in a.items() if re.fullmatch(r"-?[\d.]+", v)}
    if tag == "path":
        return a["d"]
    if tag == "circle":
        r = n["r"]
        return f"M{n['cx'] - r:g},{n['cy']:g}a{r:g},{r:g} 0 1,0 {2 * r:g},0a{r:g},{r:g} 0 1,0 {-2 * r:g},0"
    if tag == "line":
        return f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}"
    if tag == "rect":
        x, y, w, h, r = n.get("x", 0), n.get("y", 0), n["width"], n["height"], n.get("rx", 0)
        arc = f"a{r:g},{r:g} 0 0,1 "
        return (f"M{x + r:g},{y:g}h{w - 2 * r:g}{arc}{r:g},{r:g}v{h - 2 * r:g}{arc}{-r:g},{r:g}h{2 * r - w:g}{arc}{-r:g},{-r:g}v{2 * r - h:g}{arc}{r:g},{-r:g}z")
    raise SystemExit(f"unknown shape: {tag}")


def lucide(name: str) -> str:
    source = (LUCIDE / f"dist/esm/icons/{name}.mjs").read_text()
    shapes = re.findall(r'\[\s*"(\w+)",\s*\{(.*?)\}\s*\]', source, re.S)
    if not shapes:
        raise SystemExit(f"no shapes in {name}")
    paths = ""
    for tag, attrs in shapes:
        d = shape(tag, dict(re.findall(r'(\w+):\s*"([^"]*)"', attrs)))
        paths += f'    <path android:pathData="{d}" android:strokeColor="#FF000000" android:strokeWidth="2" android:strokeLineCap="round" android:strokeLineJoin="round" />\n'
    return (f'{HEAD}<!-- Lucide "{name}" (https://lucide.dev, ISC License) -->\n{OPEN}'
            f'android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n{paths}</vector>\n')


def logo(colour: str) -> str:
    w, h = LOGO["width"], LOGO["height"]
    return (f'{HEAD}{OPEN}android:width="{24 * w / h:g}dp" android:height="24dp" android:viewportWidth="{w}" android:viewportHeight="{h}">\n'
            f'    <path android:pathData="{LOGO["path"]}" android:fillColor="{colour}" android:fillType="evenOdd" />\n</vector>\n')


def launcher() -> str:
    """The white logo inside the safe circle of an adaptive icon (108 units, the middle 66 are always visible)."""
    w, h = LOGO["width"], LOGO["height"]
    k = 46 / h
    return (f'{HEAD}{OPEN}android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <group android:scaleX="{k:g}" android:scaleY="{k:g}" android:translateX="{(108 - w * k) / 2:g}" android:translateY="{(108 - h * k) / 2:g}">\n'
            f'        <path android:pathData="{LOGO["path"]}" android:fillColor="#FFFFFF" android:fillType="evenOdd" />\n    </group>\n</vector>\n')


OUT.mkdir(parents=True, exist_ok=True)
for icon in ICONS:
    (OUT / f"ic_{icon.replace('-', '_')}.xml").write_text(lucide(icon))
(OUT / "logo.xml").write_text(logo(LOGO["color"]))
(OUT / "ic_launcher_foreground.xml").write_text(launcher())
print(f"wrote {len(ICONS) + 2} drawables")

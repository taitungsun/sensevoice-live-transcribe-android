"""Draws the launcher icon: 字 between sound bars on olive, a sister of SenseVoice 語音輸入.
Usage: python tools/make_icon.py NotoSansTC-Bold.otf [preview.png]   (glyph: Noto Sans TC Bold, SIL OFL 1.1)"""
import os, sys
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

RES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app/src/main/res")
OLIVE, BAR, SIZE, WIDTH = "#5E6A2B", "#D5DFA0", 38.0, 3.4
BARS = ((-29.5, 9.0), (-23.5, 17.0), (23.5, 17.0), (29.5, 9.0))   # x from centre, height; canvas 108
font = TTFont(sys.argv[1])
gs = font.getGlyphSet()
glyph = gs[font.getBestCmap()[ord("字")]]
b = BoundsPen(gs); glyph.draw(b)
x0, y0, x1, y1 = b.bounds
s = SIZE / max(x1 - x0, y1 - y0)
pen = SVGPathPen(gs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
glyph.draw(TransformPen(pen, (s, 0, 0, -s, 54 - (x0 + x1) / 2 * s, 54 + (y0 + y1) / 2 * s)))
bars = " ".join(f"M{54 + x},{54 - (h - WIDTH) / 2} V{54 + (h - WIDTH) / 2}" for x, h in BARS)
with open(os.path.join(RES, "drawable/ic_launcher_foreground.xml"), "w", encoding="utf-8", newline="\n") as f:
    f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Made by tools/make_icon.py; glyph from Noto Sans TC Bold (SIL OFL 1.1) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:strokeColor="{BAR}" android:strokeWidth="{WIDTH}" android:strokeLineCap="round" android:pathData="{bars}" />
    <path android:fillColor="#FFFFFF" android:pathData="{pen.getCommands()}" />
</vector>
''')

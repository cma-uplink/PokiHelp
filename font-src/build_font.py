"""Build the app pixel font (app/src/main/res/font/app_pixel.ttf) from glyphs.txt.

Each glyph is a pixel bitmap. Pixels are merged into the outline of each connected
ink region (holes included), so contours never overlap and adjacent pixels never
leave seams. Outer contours run clockwise and holes counter-clockwise, as TrueType
expects. Metrics match Departure Mono so the font is a drop-in replacement.

Usage: python build_font.py   (needs fontTools)
"""
from __future__ import annotations

import os
import re
import sys

from fontTools.agl import UV2AGL
from fontTools.fontBuilder import FontBuilder
from fontTools.misc.timeTools import timestampNow
from fontTools.pens.ttGlyphPen import TTGlyphPen

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "glyphs.txt")
OUT = os.path.join(HERE, "..", "app", "src", "main", "res", "font", "app_pixel.ttf")

# ---- metrics (font units), copied from Departure Mono so layouts stay identical
UPM = 550
PX = 50                # one pixel
CELL = 7               # pixels per advance
ADVANCE = CELL * PX    # 350
ASCENT = 550           # 11 px
DESCENT = -150         # 3 px
LINE_GAP = 0
CAP_HEIGHT = 400       # 8 px
X_HEIGHT = 300         # 6 px
UNDERLINE_POS = -55
UNDERLINE_THICK = 30
MAX_Y = ASCENT // PX - 1   # highest pixel row allowed (10)
MIN_Y = DESCENT // PX      # lowest pixel row allowed (-3)

FAMILY = "Wardeko Pixel"
STYLE = "Regular"
PS_NAME = "WardekoPixel-Regular"
VERSION = "1.000"
COPYRIGHT = "Copyright 2026 14bit Apps"
MANUFACTURER = "14bit Apps"
LICENSE = ("Original work owned by 14bit Apps. All rights reserved. "
           "No license is granted until the owner publishes one.")


class Glyph:
    def __init__(self, key, top=7, mark=None):
        self.key = key          # "U+0041", ".notdef" or "@acute"
        self.top = top
        self.mark = mark
        self.rows: list[str] = []
        self.pixels: set[tuple[int, int]] = set()   # (col, y)

    def finish(self, line_no):
        for i, row in enumerate(self.rows):
            if len(row) == 5:
                offset = 1
            elif len(row) == 7:
                offset = 0
            else:
                sys.exit(f"{self.key}: row {i + 1} has {len(row)} pixels; use 5 or 7 (near line {line_no})")
            y = self.top - i
            for c, ch in enumerate(row):
                if ch == "#":
                    self.pixels.add((c + offset, y))


def parse(path):
    glyphs: dict[str, Glyph] = {}
    composes, aliases = [], []
    cur = None
    for n, raw in enumerate(open(path, encoding="utf-8"), 1):
        line = raw.strip()
        if not line or line.startswith(";"):
            continue
        if line.startswith("=="):
            if cur:
                cur.finish(n)
            parts = line[2:].split()
            key, opts = parts[0], dict(p.split("=", 1) for p in parts[1:])
            if key in glyphs:
                sys.exit(f"duplicate glyph {key} at line {n}")
            cur = Glyph(key, int(opts.get("top", 7)), opts.get("mark"))
            glyphs[key] = cur
        elif line.startswith("compose"):
            composes.append(line.split()[1:])
        elif line.startswith("alias"):
            aliases.append(line.split()[1:])
        elif re.fullmatch(r"[#.]+", line):
            if cur is None:
                sys.exit(f"pixel row outside a glyph at line {n}")
            cur.rows.append(line)
        else:
            sys.exit(f"cannot read line {n}: {raw!r}")
    if cur:
        cur.finish(n)

    for target, base, mark in composes:
        b, m = glyphs[base], glyphs[mark]
        g = Glyph(target)
        g.pixels = set(b.pixels)
        mys = [y for _, y in m.pixels]
        bys = [y for _, y in b.pixels]
        if m.mark == "above":
            shift = (max(bys) + 2) - min(mys)     # one empty row between letter and mark
        else:
            shift = (min(bys) - 1) - max(mys)     # mark hangs just below the letter
        g.pixels |= {(c, y + shift) for c, y in m.pixels}
        glyphs[target] = g
    for target, base in aliases:
        g = Glyph(target)
        g.pixels = set(glyphs[base].pixels)
        glyphs[target] = g
    return glyphs


def trace(pixels):
    """Outline of a pixel set as closed polygons in pixel coordinates.

    Directed boundary edges keep ink on the right (clockwise outers, counter-clockwise
    holes). Where two pixels touch only at a corner, the walk takes the right turn so
    each region keeps its own contour."""
    edges = {}   # start point -> list of end points
    def add(a, b):
        edges.setdefault(a, []).append(b)
    for (x, y) in pixels:
        if (x - 1, y) not in pixels:
            add((x, y), (x, y + 1))
        if (x, y + 1) not in pixels:
            add((x, y + 1), (x + 1, y + 1))
        if (x + 1, y) not in pixels:
            add((x + 1, y + 1), (x + 1, y))
        if (x, y - 1) not in pixels:
            add((x + 1, y), (x, y))

    def right_turn_rank(d_in, d_out):
        # cross product z < 0 means a right turn (y up); prefer right, then straight, then left
        cross = d_in[0] * d_out[1] - d_in[1] * d_out[0]
        return 0 if cross < 0 else (1 if cross == 0 else 2)

    contours = []
    while edges:
        start = next(iter(edges))
        pts = [start]
        prev, cur = start, edges[start].pop()
        if not edges[start]:
            del edges[start]
        while cur != start:
            pts.append(cur)
            outs = edges[cur]
            d_in = (cur[0] - prev[0], cur[1] - prev[1])
            outs.sort(key=lambda p: right_turn_rank(d_in, (p[0] - cur[0], p[1] - cur[1])))
            nxt = outs.pop(0)
            if not outs:
                del edges[cur]
            prev, cur = cur, nxt
        # drop points in the middle of straight runs
        simple = []
        k = len(pts)
        for i in range(k):
            a, b, c = pts[i - 1], pts[i], pts[(i + 1) % k]
            if (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]) != 0:
                simple.append(b)
        contours.append(simple)
    return contours


def glyph_name(key):
    if key.startswith("U+"):
        cp = int(key[2:], 16)
        return UV2AGL.get(cp, f"uni{cp:04X}")
    return key.lstrip("@")


def build():
    glyphs = parse(SRC)
    order = [".notdef"] + sorted(
        (k for k in glyphs if k.startswith("U+")), key=lambda k: int(k[2:], 16))
    names, cmap, glyf, hmtx = [], {}, {}, {}
    for key in order:
        g = glyphs[key]
        for c, y in g.pixels:
            if not (0 <= c < CELL and MIN_Y <= y <= MAX_Y):
                sys.exit(f"{key}: pixel ({c},{y}) is outside the cell")
        name = glyph_name(key)
        names.append(name)
        if key.startswith("U+"):
            cmap[int(key[2:], 16)] = name
        pen = TTGlyphPen(None)
        for contour in trace(g.pixels):
            pen.moveTo((contour[0][0] * PX, contour[0][1] * PX))
            for x, y in contour[1:]:
                pen.lineTo((x * PX, y * PX))
            pen.closePath()
        glyf[name] = pen.glyph()
        lsb = min((c for c, _ in g.pixels), default=0) * PX
        hmtx[name] = (ADVANCE, lsb)

    fb = FontBuilder(UPM, isTTF=True)
    fb.setupGlyphOrder(names)
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyf)
    fb.setupHorizontalMetrics(hmtx)
    fb.setupHorizontalHeader(ascent=ASCENT, descent=DESCENT, lineGap=LINE_GAP)
    fb.setupNameTable({
        "copyright": COPYRIGHT,
        "familyName": FAMILY,
        "styleName": STYLE,
        "uniqueFontIdentifier": f"{VERSION};14BIT;{PS_NAME}",
        "fullName": f"{FAMILY} {STYLE}",
        "version": f"Version {VERSION}",
        "psName": PS_NAME,
        "manufacturer": MANUFACTURER,
        "designer": MANUFACTURER,
        "licenseDescription": LICENSE,
        "typographicFamily": FAMILY,
        "typographicSubfamily": STYLE,
    })
    fb.setupOS2(
        version=4,
        xAvgCharWidth=ADVANCE,
        usWeightClass=400,
        usWidthClass=5,
        fsType=0,
        sTypoAscender=ASCENT,
        sTypoDescender=DESCENT,
        sTypoLineGap=LINE_GAP,
        usWinAscent=ASCENT,
        usWinDescent=-DESCENT,
        sxHeight=X_HEIGHT,
        sCapHeight=CAP_HEIGHT,
        fsSelection=(1 << 6) | (1 << 7),   # REGULAR + USE_TYPO_METRICS, as Departure
        achVendID="NONE",
        panose={"bFamilyType": 2, "bSerifStyle": 0, "bWeight": 5, "bProportion": 9,   # Latin text, monospaced
                "bContrast": 0, "bStrokeVariation": 0, "bArmStyle": 0, "bLetterForm": 0,
                "bMidline": 0, "bXHeight": 0},
        ulCodePageRange1=1,                            # Latin 1
        usDefaultChar=0,
        usBreakChar=0x20,
        usMaxContext=0,
    )
    fb.setupPost(isFixedPitch=1, underlinePosition=UNDERLINE_POS,
                 underlineThickness=UNDERLINE_THICK)
    now = timestampNow()
    fb.setupHead(unitsPerEm=UPM, fontRevision=float(VERSION), lowestRecPPEM=11,
                 created=now, modified=now)
    fb.font["head"].flags |= (1 << 3)   # integer ppem scaling keeps pixels on the grid
    fb.font["OS/2"].recalcUnicodeRanges(fb.font)
    fb.save(OUT)
    print(f"wrote {OUT}: {len(names)} glyphs, {len(cmap)} code points")


if __name__ == "__main__":
    build()

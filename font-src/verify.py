"""Check app_pixel.ttf against Departure Mono's metrics and the app's character use.

Usage: python verify.py <departure_mono.otf> <app/src/main/java>

1. Metrics: every advance, ascender/descender/lineGap (hhea, typo, win), UPM,
   cap height, x-height, fixed pitch.
2. Outlines: rasterise every glyph back to pixels (nonzero winding at pixel centres)
   and compare with glyphs.txt, so the outline builder is proven exact.
3. Coverage: printable ASCII + the required list + every non-ASCII character in the
   app's Kotlin string literals and bundled JSON assets.
Exit code 1 if any check fails.
"""
import os
import re
import sys
import unicodedata

from fontTools.pens.recordingPen import RecordingPen
from fontTools.ttLib import TTFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_font as B  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
failed = False


def fail(msg):
    global failed
    failed = True
    print("FAIL", msg)


def metrics(new, old):
    rows = []
    def cmp(label, a, b):
        rows.append((label, a, b, "ok" if a == b else "DIFF"))
        if a != b:
            fail(f"{label}: new {a} vs Departure {b}")
    cmp("unitsPerEm", new["head"].unitsPerEm, old["head"].unitsPerEm)
    cmp("hhea ascender", new["hhea"].ascent, old["hhea"].ascent)
    cmp("hhea descender", new["hhea"].descent, old["hhea"].descent)
    cmp("hhea lineGap", new["hhea"].lineGap, old["hhea"].lineGap)
    for f in ("sTypoAscender", "sTypoDescender", "sTypoLineGap", "usWinAscent",
              "usWinDescent", "sCapHeight", "sxHeight", "xAvgCharWidth", "fsSelection"):
        cmp(f"OS/2 {f}", getattr(new["OS/2"], f), getattr(old["OS/2"], f))
    cmp("post isFixedPitch", new["post"].isFixedPitch, old["post"].isFixedPitch)
    cmp("post underlinePosition", new["post"].underlinePosition, old["post"].underlinePosition)
    cmp("post underlineThickness", new["post"].underlineThickness, old["post"].underlineThickness)
    old_adv = {a for a, _ in old["hmtx"].metrics.values()}
    new_adv = {a for a, _ in new["hmtx"].metrics.values()}
    cmp("advance widths (set)", sorted(new_adv), sorted(old_adv))
    bad = [n for n, (a, _) in new["hmtx"].metrics.items() if a != 350]
    if bad:
        fail(f"glyphs with advance != 350: {bad}")
    print(f"{'metric':28} {'Bitto Pixel':>14} {'Departure':>14}")
    for label, a, b, s in rows:
        print(f"{label:28} {str(a):>14} {str(b):>14}  {s}")
    print(f"advance check: {len(new['hmtx'].metrics)} glyphs, all 350: {not bad}")


def winding(contours, px, py):
    w = 0
    for c in contours:
        for i in range(len(c)):
            (x0, y0), (x1, y1) = c[i], c[(i + 1) % len(c)]
            if y0 <= py < y1 and px < x0 + (py - y0) * (x1 - x0) / (y1 - y0):
                w += 1
            elif y1 <= py < y0 and px < x0 + (py - y0) * (x1 - x0) / (y1 - y0):
                w -= 1
    return w


def outlines(new):
    src = B.parse(B.SRC)
    gs = new.getGlyphSet()
    cmap = new.getBestCmap()
    bad = 0
    for key, g in src.items():
        if key.startswith("@"):
            continue
        name = ".notdef" if key == ".notdef" else cmap[int(key[2:], 16)]
        rec = RecordingPen()
        gs[name].draw(rec)
        contours, cur = [], []
        for op, args in rec.value:
            if op == "moveTo":
                cur = [args[0]]
            elif op == "lineTo":
                cur.append(args[0])
            elif op in ("closePath", "endPath"):
                contours.append(cur)
            else:
                fail(f"{name}: unexpected curve op {op}")
        got = set()
        for c in range(B.CELL):
            for y in range(B.MIN_Y, B.MAX_Y + 1):
                w = winding(contours, (c + 0.5) * B.PX, (y + 0.5) * B.PX)
                if w not in (0, -1):   # clockwise ink gives -1 with this ray rule
                    fail(f"{name}: winding {w} at ({c},{y}); overlap or bad direction")
                if w:
                    got.add((c, y))
        if got != g.pixels:
            bad += 1
            fail(f"{name}: outline differs from bitmap")
    print(f"outline round-trip: {len(src) - sum(k.startswith('@') for k in src)} glyphs, {bad} mismatches")


REQUIRED = ("éÉèêàçñöü·•→←↑↓−–—×÷…✓°±′″‘’“”▾▸♂♀★%€")
# deliberately not drawn, with reasons
SKIP = {
    0x200B: "zero width space: default-ignorable, must stay zero-width; Departure lacks it too, so the system handles it as now",
    0x2060: "word joiner: default-ignorable, same as U+200B",
    0x215B: "⅛ appears only in a code comment (MatchFinderLogic.kt), never in UI text",
    0x1F34B: "emoji (lemon) in meta JSON; colour emoji come from the system emoji font",
    0x1F3C6: "emoji (trophy) in meta JSON; system emoji font",
    0x1F451: "emoji (crown) in meta JSON; system emoji font",
}


def app_chars(java_root):
    found = {}
    lit = re.compile(r'"((?:[^"\\]|\\.)*)"')
    for dp, _, fn in os.walk(java_root):
        for n in fn:
            if not n.endswith(".kt"):
                continue
            p = os.path.join(dp, n)
            for i, line in enumerate(open(p, encoding="utf-8")):
                s = line.strip()
                if s.startswith(("//", "*", "/*")):
                    continue
                # string literals, \\uXXXX escapes and char literals
                chunks = lit.findall(line) + re.findall(r"'(.)'", line)
                chunks += [chr(int(u, 16)) for u in re.findall(r"\\u([0-9a-fA-F]{4})", line)]
                # anything non-ASCII outside comments counts too (catches nested ${"..."} quoting)
                code = line.split("//")[0]
                chunks.append(code)
                for chunk in chunks:
                    for ch in chunk:
                        if ord(ch) > 0x7E:
                            found.setdefault(ord(ch), f"{os.path.relpath(p, java_root)}:{i + 1}")
    assets = os.path.join(os.path.dirname(java_root), "assets")
    for dp, _, fn in os.walk(assets):
        for n in fn:
            p = os.path.join(dp, n)
            for i, line in enumerate(open(p, encoding="utf-8", errors="ignore")):
                for ch in line:
                    if ord(ch) > 0x7E:
                        found.setdefault(ord(ch), f"assets/{os.path.relpath(p, assets)}:{i + 1}")
    return found


def coverage(new, java_root):
    cmap = new.getBestCmap()
    want = {c: "ASCII" for c in range(0x20, 0x7F)}
    for ch in REQUIRED:
        want.setdefault(ord(ch), "required list")
    app = app_chars(java_root)
    for c, where in app.items():
        want.setdefault(c, f"app: {where}")
    covered = sorted(c for c in want if c in cmap)
    skipped = sorted(c for c in want if c not in cmap and c in SKIP)
    missing = sorted(c for c in want if c not in cmap and c not in SKIP)
    print(f"\ncoverage: {len(want)} wanted, {len(covered)} covered, {len(missing)} missing, {len(skipped)} skipped")
    print("app non-ASCII characters:")
    for c in sorted(app):
        state = "covered" if c in cmap else ("skipped" if c in SKIP else "MISSING")
        print(f"  U+{c:04X} {unicodedata.name(chr(c), '?'):40} {state:8} {app[c]}")
    for c in skipped:
        print(f"  skipped U+{c:04X}: {SKIP[c]}")
    for c in missing:
        fail(f"missing U+{c:04X} {unicodedata.name(chr(c), '?')} ({want[c]})")
    extra = sorted(c for c in cmap if c not in want)
    print(f"extra code points beyond the app's needs: {len(extra)} "
          f"(Latin-1 letters and symbols)")


def main():
    departure, java_root = sys.argv[1], sys.argv[2]
    new = TTFont(os.path.join(HERE, "..", "app", "src", "main", "res", "font", "app_pixel.ttf"))
    old = TTFont(departure)
    metrics(new, old)
    outlines(new)
    coverage(new, java_root)
    names = {r.nameID: r.toUnicode() for r in new["name"].names if r.platformID == 3}
    print(f"\nname table: family={names.get(1)!r} copyright={names.get(0)!r} version={names.get(5)!r}")
    print("\nRESULT:", "FAIL" if failed else "PASS")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()

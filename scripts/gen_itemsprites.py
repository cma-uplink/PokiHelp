# Regenerates app/src/main/java/app/pokihelp/core/domain/ItemSprites.kt from Showdown items data.
# Usage: python -I scripts/gen_itemsprites.py <items.js> app/src/main/assets/champions.json > ItemSprites.kt
# items.js: https://play.pokemonshowdown.com/data/items.js (data only; this script parses it, never runs it).
import sys, json, re

src = open(sys.argv[1], encoding="utf-8").read()
champ = json.load(open(sys.argv[2], encoding="utf-8"))
# reuse parser
start = src.index("{", src.index("BattleItems")) + 1
entries = {}
i = start; n = len(src)
def skip_str(i):
    q = src[i]; i += 1
    while src[i] != q:
        if src[i] == "\\": i += 1
        i += 1
    return i + 1
key_re = re.compile(r"\s*,?\s*([A-Za-z0-9_]+|\"[^\"]+\")\s*:\s*\{")
while i < n:
    m = key_re.match(src, i)
    if not m: break
    key = m.group(1).strip('"')
    j = m.end(); depth = 1; top = []; seg_start = j
    while depth:
        c = src[j]
        if c in "\"'`":
            if depth == 1: top.append(src[seg_start:j])
            j = skip_str(j); seg_start = j; continue
        if c in "{[":
            if depth == 1: top.append(src[seg_start:j])
            depth += 1
        elif c in "}]":
            depth -= 1
            if depth == 1: seg_start = j + 1
            if depth == 0: top.append(src[seg_start:j])
        j += 1
    sm = re.search(r"(?:^|[,{\s])spritenum\s*:\s*(\d+)", " ".join(top))
    entries[key] = int(sm.group(1)) if sm else None
    i = j
withnum = {k: v for k, v in entries.items() if v is not None and re.fullmatch(r"[a-z0-9]+", k)}
print("entries", len(entries), "with spritenum", len(withnum), "max", max(withnum.values()), file=sys.stderr)
print("no spritenum:", [k for k,v in entries.items() if v is None], file=sys.stderr)
ids = sorted(withnum)
pairs = [f"{k}:{withnum[k]}" for k in ids]
lines = []
cur = ""
for p in pairs:
    if len(cur) + len(p) + 1 > 110:
        lines.append(cur); cur = p
    else:
        cur = (cur + " " + p) if cur else p
lines.append(cur)
body = "\r\n".join("        " + l for l in lines)
kt = open(sys.argv[4], encoding="utf-8").read().replace("@@DATA@@", body).replace("@@COUNT@@", str(len(pairs)))
kt = kt.replace("\r\n", "\n").replace("\n", "\r\n")
open(sys.argv[3], "w", encoding="utf-8", newline="").write(kt)


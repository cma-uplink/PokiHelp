"""Design 0.51 boards: sizes and side-by-side sheets.
  python -I tools/boards/boards.py sizes                writes app/src/test/boards/boards.tsv (id, folder, width dp, height dp, frame x)
  python -I tools/boards/boards.py sheet <id or folder prefix>...   design light | app light | design dark | app dark -> app/build/boards/sheets
The app's pictures come from BoardTest (app/build/boards/<id>-light.png and -dark.png)."""
import glob, os, sys
from PIL import Image, ImageDraw
SRC = 'C:/Claude Projects/PokiHelp-design/wardeko-0.51/designs/screens/'
ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')).replace('\\', '/')
TSV = ROOT + '/app/src/test/boards/boards.tsv'
OUT = ROOT + '/app/build/boards/'

def frame(i):
    """The light frame's box in the picture: the first big block that is not the board's grey."""
    px = i.load(); grey = px[2, 2]; x0 = 48; w, h = i.size
    # The frame is the longest run of non-grey rows at its left edge column.
    best = (0, 0); start = None
    for y in range(h):
        on = all(px[x0 + d, y] != grey for d in (0, 1, 2, 9, 30))
        if on and start is None: start = y
        if start is not None and (not on or y == h - 1):
            if y - start > best[1] - best[0]: best = (start, y)
            start = None
    y0, y1 = best; m = (y0 + y1) // 2; x1 = x0
    while x1 < w and any(px[x1, yy] != grey for yy in range(y0 + 4, y1 - 4, max(1, (y1 - y0) // 40))): x1 += 1
    return x0, y0, x1, y1

def sizes():
    rows = []
    for p in sorted(glob.glob(SRC + '*/*.png')):
        i = Image.open(p).convert('RGB'); x0, y0, x1, y1 = frame(i)
        rows.append((os.path.basename(p)[:-4], os.path.basename(os.path.dirname(p)), 360 if 356 < (x1 - x0) // 2 < 366 else (x1 - x0) // 2, (y1 - y0) // 2, y0))
    with open(TSV, 'w', encoding='utf-8', newline='\n') as f:
        for r in rows: f.write('\t'.join(map(str, r)) + '\n')
    return rows

def table(): return {l.split('\t')[0]: l.rstrip('\n').split('\t') for l in open(TSV, encoding='utf-8')}

def sheet(args):
    os.makedirs(OUT + 'sheets', exist_ok=True); missing = []; n = 0
    for bid, (_, folder, w, h, y0) in table().items():
        if args and not any(bid == a or bid.startswith(a + '-') or folder.startswith(a) for a in args): continue
        w, h, y0 = int(w) * 2, int(h) * 2, int(y0); d = Image.open(f'{SRC}{folder}/{bid}.png').convert('RGB'); ims = []
        for k, look in enumerate(('light', 'dark')):
            x = 48 + k * (w + 48); ims.append(('design ' + look, d.crop((x, y0, min(x + w, d.width), y0 + h)))); a = f'{OUT}{bid}-{look}.png'
            if os.path.exists(a): ims.append(('app ' + look, Image.open(a).convert('RGB')))
            else: missing.append(bid + '-' + look); ims.append(('app ' + look + ' MISSING', Image.new('RGB', (w, 200), (150, 30, 30))))
        s = 0.5 if w > 1000 else 1
        if s != 1: ims = [(t, i.resize((int(i.width * s), int(i.height * s)), Image.LANCZOS)) for t, i in ims]
        rows = [ims[:2], ims[2:]] if s != 1 else [ims]
        W = max(sum(i.width + 16 for _, i in r) for r in rows); H = sum(max(i.height for _, i in r) + 26 for r in rows)
        o = Image.new('RGB', (W, H), (120, 120, 120)); g = ImageDraw.Draw(o); y = 0
        for r in rows:
            x = 0
            for t, i in r: g.text((x + 4, y + 6), t, fill='white'); o.paste(i, (x, y + 24)); x += i.width + 16
            y += max(i.height for _, i in r) + 26
        o.save(f'{OUT}sheets/{bid}.png'); n += 1
    print(n, 'sheets in', OUT + 'sheets'); print('missing:', len(missing), ' '.join(missing[:60]))

if sys.argv[1] == 'sizes': print(len(sizes()), 'boards')
else: sheet(sys.argv[2:])

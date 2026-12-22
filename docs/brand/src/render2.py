"""Round 2: turns round2/src/mascots.txt and icons.txt into round2/svg/*.svg and round2/concepts.html.
Standard library only. Run: python render2.py
On dark backgrounds, outer outline pixels (ink K touching transparency) are drawn in the mascot's rim colour L.
"""
import os, math, re

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SVG_DIR = os.path.join(ROOT, 'svg')

CREAM, DARK = '#FBF6EA', '#0C0D26'
WALL_LIGHT = 'linear-gradient(135deg,#dfe9f5,#f3e7d3)'
WALL_DARK = 'linear-gradient(135deg,#1b2340,#3a2a4a)'
THEME_LIGHT = ('#D3E3FD', '#0B3B73')
THEME_DARK = ('#0B3B73', '#D3E3FD')
POSE_LABEL = {'idle': 'idle', 'happy': 'happy', 'error': 'error', 'think': 'thinking / scouting'}


def parse(path, head, sub):
    items, cur, block = [], None, None
    for raw in open(path, encoding='utf-8'):
        line = raw.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        if line.startswith('@' + head):
            ident, name = [s.strip() for s in line[len(head) + 1:].split('|')]
            cur = dict(id=ident, name=name, pal={}, grids={}, order=[])
            items.append(cur)
        elif line.startswith(sub + ' '):
            block = line.split()[1]
            cur['grids'][block] = []
            cur['order'].append(block)
        elif re.fullmatch(r'[A-Z]=[0-9A-Fa-f]{6}', line):
            k, v = line.split('=')
            cur['pal'][k] = '#' + v
        else:
            cur['grids'][block].append(line)
    return items


def rimmed(grid):
    """Outer ink pixels become L (the light rim) for dark backgrounds."""
    n = len(grid)
    out = [list(r) for r in grid]
    for y in range(n):
        for x in range(n):
            if grid[y][x] != 'K':
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if not (0 <= xx < n and 0 <= yy < n) or grid[yy][xx] == '.':
                    out[y][x] = 'L'
                    break
    return [''.join(r) for r in out]


def runs(grid, pal, unit=1, ox=0, oy=0, override=None):
    out = []
    for y, row in enumerate(grid):
        x = 0
        while x < len(row):
            c = row[x]
            if c == '.':
                x += 1; continue
            x2 = x
            while x2 + 1 < len(row) and row[x2 + 1] == c:
                x2 += 1
            fill = override or pal[c]
            out.append(f'<rect x="{ox + x * unit}" y="{oy + y * unit}" width="{(x2 - x + 1) * unit}" height="{unit}" fill="{fill}"/>')
            x = x2 + 1
    return ''.join(out)


def svg_grid(grid, pal, px, override=None):
    n = len(grid)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="0 0 {n} {n}" '
            f'shape-rendering="crispEdges">{runs(grid, pal, override=override)}</svg>')


def squircle_path(cx=54, cy=54, r=36, n=4.0, steps=96):
    pts = []
    for i in range(steps):
        t = 2 * math.pi * i / steps
        c, s = math.cos(t), math.sin(t)
        x = cx + r * math.copysign(abs(c) ** (2 / n), c)
        y = cy + r * math.copysign(abs(s) ** (2 / n), s)
        pts.append(f'{x:.2f},{y:.2f}')
    return 'M' + ' L'.join(pts) + 'Z'


def icon_svg(ic, px, mask, mono=None, uid='x'):
    u = 3
    clip = '<circle cx="54" cy="54" r="36"/>' if mask == 'circle' else f'<path d="{squircle_path()}"/>'
    if mono:
        bgc, fgc = mono
        layers = f'<rect x="0" y="0" width="108" height="108" fill="{bgc}"/>' + runs(ic['grids']['mono'], {}, u, override=fgc)
    else:
        layers = runs(ic['grids']['bg'], ic['pal'], u) + runs(ic['grids']['fg'], ic['pal'], u)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="18 18 72 72" shape-rendering="crispEdges">'
            f'<defs><clipPath id="c{uid}">{clip}</clipPath></defs><g clip-path="url(#c{uid})">{layers}</g></svg>')


def layer_svg(ic, layer, px):
    u = 3
    body = runs(ic['grids'][layer], ic['pal'], u, override='#2A1F35' if layer == 'mono' else None)
    guide = ('<rect x="18" y="18" width="72" height="72" fill="none" stroke="#e33" stroke-width="0.6" stroke-dasharray="2 2"/>'
             '<circle cx="54" cy="54" r="33" fill="none" stroke="#e33" stroke-width="0.6"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="0 0 108 108" shape-rendering="crispEdges">'
            f'<rect width="108" height="108" fill="#fff"/>{body}{guide}</svg>')


def main():
    os.makedirs(SVG_DIR, exist_ok=True)
    mascots = parse(os.path.join(HERE, 'mascots.txt'), 'mascot', 'pose')
    icons = parse(os.path.join(HERE, 'icons.txt'), 'icon', 'layer')
    h = ['<!DOCTYPE html><html><head><meta charset="utf-8"><title>Brand concepts, round 2</title><style>',
         'body{margin:0;font:14px/1.4 "Segoe UI",sans-serif;background:#e9e4d8;color:#2A1F35}',
         'h1{margin:16px 24px 4px;font-size:22px}h2{margin:16px 24px 6px;font-size:17px}p.n{margin:0 24px 8px;color:#5A4C62}',
         '.row{display:flex;flex-wrap:wrap;gap:10px;margin:0 24px 10px;align-items:stretch}',
         '.pan{padding:10px 12px;border-radius:8px;display:flex;gap:16px;align-items:flex-end}',
         '.pan.l{background:' + CREAM + ';border:1px solid #C4B48E}.pan.d{background:' + DARK + ';color:#F6EEDA}',
         '.pose{display:flex;gap:6px;align-items:flex-end}.lab{font-size:11px;opacity:.75;text-align:center}',
         '.cell{display:flex;flex-direction:column;align-items:center;gap:3px}',
         '.wall{padding:14px 16px;border-radius:8px;display:flex;gap:14px;align-items:center}',
         '.wl{background:' + WALL_LIGHT + '}.wd{background:' + WALL_DARK + ';color:#eee}',
         'svg{image-rendering:pixelated;display:block}</style></head><body>',
         '<h1>Mascot and launcher icon concepts, round 2: the guide in the dark</h1>'
         '<p class="n">Original pixel drawings. 32&times;32 mascots at 1x, 1.5x (about 48dp at mdpi) and 3x. '
         'Dark panels use each mascot&rsquo;s light rim colour on the outer outline. Icons: 108-unit adaptive canvas, 36&times;36 cells of 3.</p>']
    # 48dp line-up
    h.append('<h2>All six at 48px, idle and thinking</h2><div class="row">')
    for cls in ('l', 'd'):
        h.append(f'<div class="pan {cls}">')
        for m in mascots:
            cells = ''
            for pose in ('idle', 'think'):
                g = m['grids'][pose]
                cells += svg_grid(rimmed(g) if cls == 'd' else g, m['pal'], 48)
            h.append(f'<div class="cell"><div class="pose">{cells}</div><div class="lab">{m["name"].split(" ")[0]}</div></div>')
        h.append('</div>')
    h.append('</div>')
    uid = 0
    for i, m in enumerate(mascots, 1):
        h.append(f'<h2>Mascot {i}: {m["name"]} <span style="font-weight:400;font-size:12px">({len(m["pal"])} colours incl. rim)</span></h2><div class="row">')
        for cls in ('l', 'd'):
            h.append(f'<div class="pan {cls}">')
            for pose in m['order']:
                g = m['grids'][pose]
                gg = rimmed(g) if cls == 'd' else g
                if cls == 'l':
                    open(os.path.join(SVG_DIR, f'mascot-{m["id"]}-{pose}.svg'), 'w').write(svg_grid(g, m['pal'], 128))
                else:
                    open(os.path.join(SVG_DIR, f'mascot-{m["id"]}-{pose}-dark.svg'), 'w').write(svg_grid(gg, m['pal'], 128))
                h.append('<div class="cell"><div class="pose">' + ''.join(svg_grid(gg, m['pal'], int(32 * s)) for s in (1, 1.5, 3)) +
                         f'</div><div class="lab">{POSE_LABEL.get(pose, pose)}</div></div>')
            h.append('</div>')
        h.append('</div>')
    for i, ic in enumerate(icons, 1):
        open(os.path.join(SVG_DIR, f'icon-{ic["id"]}-full.svg'), 'w').write(icon_svg(ic, 432, 'circle'))
        for layer in ('bg', 'fg', 'mono'):
            open(os.path.join(SVG_DIR, f'icon-{ic["id"]}-{layer}.svg'), 'w').write(layer_svg(ic, layer, 324))
        h.append(f'<h2>Icon {i}: {ic["name"]}</h2><div class="row">')
        for wcls in ('wl', 'wd'):
            h.append(f'<div class="wall {wcls}">')
            for mask in ('circle', 'squircle'):
                for px in (48, 96, 192):
                    uid += 1
                    h.append(f'<div class="cell">{icon_svg(ic, px, mask, uid=uid)}<div class="lab">{mask} {px}</div></div>')
            mono, lab = (THEME_LIGHT, 'themed light') if wcls == 'wl' else (THEME_DARK, 'themed dark')
            for px in (48, 96):
                uid += 1
                h.append(f'<div class="cell">{icon_svg(ic, px, "circle", mono=mono, uid=uid)}<div class="lab">{lab} {px}</div></div>')
            h.append('</div>')
        h.append('<div class="wall" style="background:#fff;border:1px solid #ccc">')
        for layer in ('bg', 'fg', 'mono'):
            h.append(f'<div class="cell">{layer_svg(ic, layer, 108)}<div class="lab">{layer} (red: 72 viewport, 66 safe)</div></div>')
        h.append('</div></div>')
    h.append('</body></html>')
    open(os.path.join(ROOT, 'concepts.html'), 'w', encoding='utf-8').write(''.join(h))
    print('mascots', len(mascots), 'icons', len(icons))


if __name__ == '__main__':
    main()

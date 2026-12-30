"""Draws the mascot, Fourteen, the knight with the 14 on his shield, in every pose, and writes the app's pictures of him.

    python knight.py            writes app/src/main/assets/mascot/<pose>_<grid>.png (one strip of frames each)
    python knight.py sheet OUT  also writes a contact sheet of every pose, light and dark

One rig draws both sizes: 96 x 96 pixels for empty states and 64 x 64 for the corner spot, whose head, sword and shield are drawn
larger and with fewer details so they stay readable. Body coordinates: x 64 is the middle, y 146 the ground. Needs Pillow.
"""
import math, os, random, sys
from PIL import Image, ImageDraw

h = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
OUT = h('141519')      # the outer outline; the app turns it to charcoal on dark pages
INK = h('120E1E')      # lines inside the figure
STEEL = [h(c) for c in ('F4F9FF', 'C6D3E4', '93A5BF', '64759A', '3F4A6E', '272D4A')]
BLUE = [h(c) for c in ('8FBCFF', '4F8CF0', '2F62C0', '234A98', '183370', '10214C')]
GOLD = [h(c) for c in ('FFF3BF', 'FFD35A', 'E8A92E', 'B87820', '7F4C18', '4F2D12')]
DARK = [h(c) for c in ('4A5580', '343D63', '252C4C', '1A2039', '12172A', '0C101E')]
CAPE = [h(c) for c in ('2C5A66', '1F4452', '173342', '112634', '0C1B28', '08131D')]
LEATH = [h(c) for c in ('C08A55', '94613A', '6E4429', '4C2D1D', '331D14', '22120D')]
PAPER = [h(c) for c in ('FFFDF2', 'F3E8CC', 'D9C79C', 'B39E70', '8A7650', '5E4F36')]
# the light of the code: bright, plain, two shades, faint
LIGHT = {
    'on': [h(c) for c in ('D6FFE9', '5CF2A6', '2EB87A', '1C7A57', '154F45')],
    'bright': [h(c) for c in ('FFFFFF', 'A8FFD2', '5CF2A6', '2EB87A', '1C7A57')],
    'off': [h(c) for c in ('A9B4C4', '7C889C', '566178', '3B455C', '262F44')],
    'red': [h(c) for c in ('FFD9D2', 'FF6B5E', 'D13B3B', '8F2430', '561B28')],
}
PLUME = LIGHT['on'] + [h('0F3833')]
RED, YELLOW, SKY, WHITE = h('E5484D'), h('FFD35A'), h('5D9FE8'), h('FFFFFF')
D3 = {'0': ["###", "# #", "# #", "# #", "###"], '1': [" # ", "## ", " # ", " # ", "###"]}
EYES = {  # full size, small size
    '1': ([" # ", "## ", " # ", " # ", "###"], ["##", " #", " #"]), '0': (["###", "# #", "# #", "# #", "###"], ["###", "# #", "###"]),
    '-': (["   ", "   ", "   ", "###", "   "], ["   ", "   ", "###"]), 'x': (["   ", "# #", " # ", "# #", "   "], ["# #", " # ", "# #"]),
    '^': (["   ", " # ", "# #", "# #", "   "], [" # ", "# #", "   "]), 'O': (["###", "# #", "# #", "# #", "###"], ["###", "# #", "###"]),
    '\\': (["   ", "#  ", "## ", "###", "   "], ["#  ", "## ", "###"]), '/': (["   ", "  #", " ##", "###", "   "], ["  #", " ##", "###"]),
    '_': (["   ", "   ", "###", " # ", "   "], ["   ", "###", " # "]),
}
STAMPS = {
    '!': [["###"] * 7 + ["   ", "###", "###"], ["##"] * 5 + ["  ", "##", "##"]],
    '?': [[" ##### ", "### ###", "##   ##", "    ###", "   ### ", "  ###  ", "  ##   ", "       ", "  ##   ", "  ##   "], [" ### ", "## ##", "   ##", "  ## ", "  ## ", "     ", "  ## "]],
    'Z': [["########", "########", "    ### ", "   ###  ", "  ###   ", " ###    ", "########", "########"], ["#####", "   ##", "  ## ", " ##  ", "#####"]],
    'z': [["######", "    ##", "   ## ", "  ##  ", " ##   ", "######"], ["####", "  # ", " #  ", "####"]],
    '*': [["   #   ", "   #   ", "  ###  ", "#######", "  ###  ", "   #   ", "   #   "], ["  #  ", "  #  ", "#####", "  #  ", "  #  "]],
    '+': [["  #  ", "  #  ", "#####", "  #  ", "  #  "], [" # ", "###", " # "]],
    'drop': [["   #  ", "  ##  ", " #### ", "######", "######", "######", " #### "], ["  # ", " ## ", "####", "####", " ## "]],
    'dot': [["###", "###", "###"], ["##", "##"]],
}


class Knight:
    def __init__(self, grid):
        self.n, self.small = grid, grid < 96
        self.s = (grid - 5) / 150            # body units to pixels; the ground is two rows above the edge
        self.px = {}
        self.T = lambda x, y: (x, y)

    # ---- drawing in body units -------------------------------------------------------------------------------------------------
    def at(self, x, y):
        x, y = self.T(x, y)
        return (self.n / 2 + (x - 64) * self.s, self.n - 2 + (y - 148) * self.s)

    def cell(self, x, y):
        x, y = self.at(x, y)
        return math.floor(x), math.floor(y)

    def mask(self, pts, ell=False):
        """the pixels at least half covered"""
        k = 6
        p = [self.at(*q) for q in pts]
        im = Image.new('L', (self.n * k, self.n * k)); d = ImageDraw.Draw(im)
        if ell:
            (x, y), (r, _) = p[0], ell if isinstance(ell, tuple) else (ell, 0)
            r *= self.s; d.ellipse([(x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k], fill=255)
        else:
            d.polygon([(x * k, y * k) for x, y in p], fill=255)
        a = im.resize((self.n, self.n), Image.BOX).load()
        return {(x, y) for x in range(self.n) for y in range(self.n) if a[x, y] >= 122}

    def shade(self, m, ramp, mode='cyl', bias=0, line=INK):
        """one plate: a line round it, light from the upper left, a light top edge and a dark bottom edge"""
        if not m: return m
        if line:
            for x, y in m:
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if (x + a, y + b) not in m: self.px[(x + a, y + b)] = line
        ys = [y for _, y in m]; y0, y1 = min(ys), max(ys); rows = {}
        for x, y in m:
            r = rows.setdefault(y, [x, x]); r[0] = min(r[0], x); r[1] = max(r[1], x)
        for x, y in m:
            l, r = rows[y]; u = (x - l + .5) / (r - l + 1); v = (y - y0) / max(1, y1 - y0)
            if mode == 'cyl': s = [2, 1, 1, 2, 2, 3, 3, 4, 4, 3][min(9, int(u * 10))] + (v > .7)
            elif mode == 'flat': s = 2 + (v > .75)
            elif mode == 'facet': s = (1 if u < .5 else 3) + (v > .6)
            else:
                q = math.hypot(u - .32, (v - .25) * 1.05)
                s = 0 if q < .1 else 1 if q < .27 else 2 if q < .48 else 3 if q < .68 else 4
            s += bias
            if (x, y - 1) not in m or ((x - 1, y) not in m and u < .5): s -= 1
            if y1 - y0 > 2 and ((x, y + 1) not in m or ((x + 1, y) not in m and u > .5)): s += 1
            self.px[(x, y)] = ramp[max(0, min(5, s))]
        return m

    def P(self, pts, ramp, mode='cyl', bias=0, line=INK): return self.shade(self.mask(pts), ramp, mode, bias, line)
    def ball(self, x, y, r, ramp, bias=0): return self.shade(self.mask([(x, y)] * 2, r), ramp, 'ball', bias)

    def limb(self, a, b, wa, wb, ramp, bias=0):
        dx, dy = b[0] - a[0], b[1] - a[1]; q = math.hypot(dx, dy) or 1; nx, ny = -dy / q, dx / q
        return self.P([(a[0] + nx * wa, a[1] + ny * wa), (b[0] + nx * wb, b[1] + ny * wb), (b[0] - nx * wb, b[1] - ny * wb), (a[0] - nx * wa, a[1] - ny * wa)], ramp, 'flat', bias)

    def line(self, pts, c, only=None):
        p = [self.at(*q) for q in pts]
        for (x0, y0), (x1, y1) in zip(p, p[1:]):
            n = max(1, math.ceil(max(abs(x1 - x0), abs(y1 - y0)) * 2))
            for i in range(n + 1):
                q = (math.floor(x0 + (x1 - x0) * i / n), math.floor(y0 + (y1 - y0) * i / n))
                if only is None or q in only: self.px[q] = c

    def trim(self, m, ramp):
        for x, y in m:
            if (x, y + 1) not in m: self.px[(x, y)] = ramp[2 if x < self.n * .55 else 3]

    def glyph(self, rows, x, y, c, only=None):
        for j, r in enumerate(rows):
            for i, q in enumerate(r):
                if q == '#' and (only is None or (x + i, y + j) in only): self.px[(x + i, y + j)] = c

    def moved(self, f):
        old = self.T; self.T = lambda x, y: old(*f(x, y)); return old

    # ---- the knight ------------------------------------------------------------------------------------------------------------
    def draw(self, **k):
        g = dict(body=0, lean=0, feet=(0, 0), stride=0, head=0, hx=0, hy=0, look=0, eyes='10', light='on', eye_light=None, item='sword', hand=(20, 82), elbow=(37, 84), angle=0,
                 shield=(98, 76), tilt=0, sway=0, rain=0, stamps=(), glint=None, shield_arm=None)
        g.update(k); G = LIGHT[g['light']]; S = self.small; body = g['body']; P = self.P
        base = self.T
        upper = lambda x, y: (x + g['lean'] * max(0, (120 - y)) / 100, y + body)

        # cape
        self.T = lambda x, y: (upper(x, y)[0] + g['sway'] * max(0, y - 60) / 90, y + body * max(0, (130 - y) / 90))
        hem = [(108, 122), (112, 143), (105, 139), (100, 147), (94, 140), (86, 146), (78, 141), (64, 146), (50, 141), (42, 146), (34, 140), (28, 147), (23, 139), (16, 143), (20, 122)]
        cape = self.mask([(44, 48), (84, 48), (96, 62), (102, 92)] + hem + [(26, 92), (34, 62)]); self.shade(cape, CAPE, 'flat')
        for x, y in cape:
            f = math.sin((x - self.n / 2) * 30 / self.n)
            if f < -.6: self.px[(x, y)] = CAPE[4]
            elif f > .8: self.px[(x, y)] = CAPE[1]
        R = random.Random(7); step = 5
        for col in range(0, self.n, step):
            head = R.randrange(6); bits = [R.choice('01') for _ in range(40)]
            for j, y in enumerate(range(self.n // 3, self.n, 7)):
                t = (head - j + g['rain']) % 6
                if t < 4 and all((col + i, y + q) in cape for i in (0, 2) for q in (0, 4)): self.glyph(D3[bits[j]], col, y, G[1 + t])

        # legs
        for side in (0, 1):
            up = g['feet'][side]; st = g['stride'] * (1 if side else -1)
            def leg(x, y, side=side, up=up, st=st):
                x = 128 - x if side else x
                q = max(0, min(1, (y - 96) / 40))
                return (x + st * q, y + body * (1 - q) - up * q)
            self.T = leg; b = side
            P([(47, 94), (62, 94), (61, 118), (48, 118)], DARK, bias=b)
            P([(45, 92), (61, 94), (59, 114), (47, 113)], BLUE, bias=b)
            shin = P([(46, 119), (60, 119), (59, 139), (47, 139)], BLUE, bias=b)
            self.line([(53, 122), (53, 136)], GOLD[2 if side else 1], shin)
            self.ball(52.5, 117, 7.6 if not S else 8, STEEL, b)
            if not S: P([(51, 112), (55, 112), (55, 120), (53, 123), (51, 120)], GOLD, 'flat', b, None)
            toe = [(43, 136), (61, 136), (61, 147), (38, 147), (38, 142)]
            if g['stride'] or g.get('right'):      # both boots point the way he walks
                toe = [(45, 136), (61, 136), (68, 142), (68, 147), (45, 147)] if not side else [(66, 136), (83, 136), (83, 147), (60, 147), (60, 142)]
                if side: toe = [(x, y) for x, y in toe]
            boot = P(toe, STEEL, bias=b)
            low = max((y for _, y in boot), default=0)
            for x, y in boot:
                if y == low: self.px[(x, y)] = GOLD[3]

        # skirt and tassets
        self.T = upper
        P([(47, 84), (81, 84), (85, 100), (64, 106), (43, 100)], DARK, 'flat', 1)
        for side in (0, 1):
            m = (lambda p: [(128 - x, y) for x, y in p]) if side else (lambda p: p)
            for dy in ((10, 0) if not S else (3,)):
                e = 2 if dy else 0
                self.trim(P(m([(44 - e, 84 + dy), (57, 85 + dy), (57, 95 + dy), (50, 98 + dy), (41 - e, 94 + dy)]), STEEL, bias=side), GOLD)
        t = P([(58, 86), (70, 86), (71, 108), (64, 117), (57, 108)], BLUE, 'facet'); self.trim(t, GOLD)
        x, y = self.cell(64, 93)
        if not S: self.glyph(D3['1'], x - 1, y - 1, G[1], t); self.glyph(D3['0'], x - 1, y + 5, G[1], t)
        # chest
        c = P([(44, 50), (84, 50), (86, 62), (80, 76), (77, 84), (51, 84), (48, 76), (42, 62)], BLUE)
        mid = self.cell(64, 60)[0]
        for x, y in c:
            v = (y - self.cell(64, 50)[1]) / (34 * self.s)
            if v < .72: self.px[(x, y)] = BLUE[(0 if v < .18 else 1 if v < .45 else 2) if x < mid else (2 if v < .25 else 3 if v < .6 else 4)]
        self.line([(45, 73), (56, 78), (64, 80), (72, 78), (83, 73)], GOLD[2], c)
        gem = P([(64, 58), (70, 64), (64, 71), (58, 64)], GOLD, 'facet')
        gx, gy = self.cell(64, 64.5)
        for a, b in ((0, 0), (-1, 0), (0, 1), (0, -1)) if not S else ((0, 0),): self.px[(gx + a, gy + b)] = G[1]
        self.px[(gx - (0 if S else 1), gy - (0 if S else 0))] = G[0]
        P([(49, 83), (79, 83), (80, 89), (48, 89)], LEATH); P([(58, 82), (70, 82), (70, 90), (58, 90)], GOLD, 'flat', -1)
        x, y = self.cell(62, 86); self.line([(62, 86), (66, 86)], GOLD[5])
        # gorget
        self.trim(P([(50, 44), (78, 44), (83, 52), (72, 57), (64, 60), (56, 57), (45, 52)], STEEL), GOLD)

        # upper arms, then the shoulder plates over them
        hand, elbow = g['hand'], g['elbow']
        if elbow: self.limb((37, 60), elbow, 6.5, 6, DARK)
        sa = g['shield_arm']                    # (elbow, hand) of the shield arm when it does not hide behind the shield
        self.limb((91, 60), sa[0] if sa else (93, 82), 6.5, 6, DARK, 1)
        for side in (0, 1):
            m = (lambda p: [(128 - x, y) for x, y in p]) if side else (lambda p: p); b = side
            if not S: self.trim(P(m([(30, 60), (47, 60), (46, 71), (38, 74), (30, 71)]), BLUE, 'cyl', b), GOLD)
            self.trim(P(m([(27, 54), (48, 53), (48, 64), (37, 68), (27, 66)]), BLUE, 'cyl', b), GOLD)
            self.trim(P(m([(25, 56), (28, 48), (35, 43), (43, 42), (50, 48), (50, 56), (40, 60), (29, 60)]), BLUE, 'ball', b), GOLD)
            P(m([(29, 50), (21, 39), (35, 45)]), GOLD, 'flat', b)
            x, y = self.cell(*m([(39, 52)])[0]); self.px[(x, y)] = GOLD[1]

        # head: plume, helm, brow, visor, eyes
        z = 1.34 if S else 1.16; ang = math.radians(g['head']); lk = g['look']
        def turn(x, y):
            x, y = (x - 64) * z, (y - 50) * z
            x, y = x * math.cos(ang) - y * math.sin(ang), x * math.sin(ang) + y * math.cos(ang)
            return upper(64 + x + g['hx'], 50 + y + g['hy'])
        self.T = turn; px = self.px; sw = g['sway'] * .35
        pl = self.mask([(62, 15), (66, 8), (75, 5), (86, 7), (94, 13 + sw), (98, 22), (99 + sw, 33), (101 + sw, 42), (94 + sw, 38), (91 + sw, 44), (87, 35), (83, 27), (77, 20), (69, 18)])
        self.shade(pl, PLUME, 'flat'); cx, cy = self.at(66, 36)
        for x, y in pl:
            d = int(math.hypot(x - cx, y - cy)) % 4
            px[(x, y)] = PLUME[[1, 2, 3, 2][d]]
            if (x, y - 1) not in pl: px[(x, y)] = PLUME[0]
        hm = P([(50, 31), (52, 20), (58, 14), (64, 12), (70, 14), (76, 20), (78, 31), (77, 42), (71, 49), (64, 52), (57, 49), (51, 42)], STEEL)
        P([(60.5, 9), (67.5, 9), (67.5, 28), (64, 32), (60.5, 28)], GOLD, 'facet')
        o = lk
        v = self.mask([(51, 30), (77, 30), (77, 40), (69, 43), (59, 43), (51, 40)])
        for q in v: px[q] = INK
        ex, ey = self.cell(64 + o, 31.5); L = LIGHT[g['eye_light'] or g['light']]
        a, b = g['eyes']; w = 1 if S else 0
        A, B = EYES[a][w], EYES[b][w]
        if S: ey += 2
        gap = 2 if not S else 1
        for rows, x0 in ((A, ex - gap - len(A[0])), (B, ex + gap)):
            if not S: 
                for j, r in enumerate(rows):       # the light round an eye
                    for i, q in enumerate(r):
                        if q == '#':
                            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                                p = (x0 + i + dx, ey + 1 + j + dy)
                                if p in v and px[p] == INK: px[p] = L[4]
            self.glyph(rows, x0, ey + (1 if not S else 0), L[1], v)
            if rows[0].strip(): self.glyph(rows[:1], x0, ey + (1 if not S else 0), L[0], v)
        brow = P([(49, 25), (60, 27), (64 + o * .5, 30), (68, 27), (79, 25), (79, 29), (69, 31), (64 + o * .5, 31 if S else 35), (59, 31), (49, 29)], GOLD, line=None if S else INK)
        self.line([(64 + o, 44), (64 + o, 51)], STEEL[0], hm); self.line([(65.6 + o, 44), (65.6 + o, 51)], STEEL[4], hm)
        for yy in (44, 47) if not S else ():
            self.line([(55 + o, yy), (60 + o, yy)], INK, hm); self.line([(69 + o, yy), (73 + o, yy)], INK, hm)
        self.trim(hm, GOLD)

        # the shield, in front of the body
        self.T = upper
        def shield(cx, top):
            t = math.radians(g['tilt']); z = 1.14 if S else 1.04
            def f(x, y):
                x, y = (x - cx) * z, (y - top - 22) * z
                return upper(cx + x * math.cos(t) - y * math.sin(t), top + 22 + x * math.sin(t) + y * math.cos(t))
            self.T = f
            def out(w, y0, hh):
                r = [(cx, y0), (cx + w * .55, y0 + 4), (cx + w, y0 + 1)] + [(cx + w * (1 if i < 9 else math.sqrt(max(0, 1 - ((i / 20 - .45) / .55) ** 1.9))), y0 + 4 + i / 20 * (hh - 4)) for i in range(21)]
                return r + [(2 * cx - x, y) for x, y in reversed(r)]
            P(out(20, top, 50), GOLD)
            if not S: P(out(17.4, top + 3.5, 43), BLUE, 'facet', 1, None)
            m = self.mask(out(16, top + 5, 40)); my = self.cell(cx, top + 5)[1]; mx = self.cell(cx, top + 20)[0]
            for x, y in m:
                q = (y - my) / (40 * self.s * z); self.px[(x, y)] = BLUE[(1 if q < .5 else 2) if x < mx else (2 if q < .35 else 3)]
            if g['glint'] is not None:
                for x, y in m:
                    if (x + y - g['glint']) % 200 in (0, 1, 2): self.px[(x, y)] = BLUE[0]
            one, four = (["##", " #", " #", " #", " #"], ["# #", "# #", "###", "  #", "  #"]) if S else (
                [" ##", "###", " ##", " ##", " ##", " ##", " ##", " ##"], ["   ##", "  ###", " ####", "## ##", "## ##", "#####", "   ##", "   ##"])
            w = len(one[0]) + 1 + len(four[0]); x0, y0 = self.cell(cx, top + (16 if S else 14)); x0 -= w // 2
            s = {(x0 + i, y0 + j) for j in range(len(one)) for i, q in enumerate(one[j] + ' ' + four[j]) if q == '#'}
            for x, y in s:
                for a in (-1, 0, 1):
                    for b in (-1, 0, 1):
                        if (x + a, y + b) not in s: self.px[(x + a, y + b)] = INK if not S else BLUE[5]
            for x, y in s: self.px[(x, y)] = WHITE if y - y0 < len(one) * .5 else h('FFE896') if S or y - y0 < len(one) * .75 else GOLD[1]
            self.T = upper

        def sword(hx, hy, angle, down=False):
            t = math.radians(angle); w = 1.35 if S else 1.1
            def f(x, y):      # drawn upright round the grip, blade up
                x, y = x * w, y
                if down: y = -y
                return upper(hx + x * math.cos(t) - y * math.sin(t), hy + x * math.sin(t) + y * math.cos(t))
            self.T = f
            ground = self.n - 2      # a blade that points down stands in the ground
            b = self.shade({q for q in self.mask([(0, -79), (5, -70), (5, -14), (-5, -14), (-5, -70)]) if q[1] < ground}, STEEL, 'facet')
            self.line([(0, -68), (0, -16)], DARK[4], b)
            if not S: self.line([(1.4, -68), (1.4, -16)], DARK[4], b)
            for i in range(12):
                y = -66 + i * 4.4
                self.line([(0, y), (0, y + (2.2 if i % 3 else .6))], G[0 if (i + g['rain']) % 4 == 0 else 1], b)
                if not S and i % 3 == 1: self.line([(1.4, y), (1.4, y + 2)], G[2], b)
            P([(-14, -17), (-8, -14), (8, -14), (14, -17), (15, -11), (7, -8), (-7, -8), (-15, -11)], GOLD, 'flat', -1)
            P([(-2.6, -8), (2.6, -8), (2.6, 11), (-2.6, 11)], LEATH, 'flat')
            self.T = upper; self.ball(*[(hx + x * math.cos(t) - y * math.sin(t), hy + x * math.sin(t) + y * math.cos(t)) for x, y in [(0, -14 if down else 14)]][0], 4.6, GOLD)

        def fist(x, y, open_=False, up=True):
            self.T = upper
            if open_:
                d = -1 if up else 1
                for a, l in ((-5.5, 9), (-1.8, 12), (1.9, 12), (5.5, 9)): self.limb((x + a, y), (x + a * 1.35, y + d * l), 1.8, 1.6, STEEL)
                self.limb((x + 5, y + 2), (x + 11, y - 3 * -d * -1), 1.9, 1.7, STEEL)
                P([(x - 7, y - 5), (x + 7, y - 5), (x + 6, y + 6), (x - 6, y + 6)], STEEL)
            else:
                m = P([(x - 7, y - 6), (x + 6.5, y - 6), (x + 7, y + 6), (x - 6.5, y + 6)], STEEL)
                for yy in (y - 2, y + 2): self.line([(x - 6, yy), (x + 4, yy)], STEEL[4], m)

        def fore(a, b):
            self.T = upper
            self.limb(a, b, 6.3, 5.6, BLUE); self.ball(a[0], a[1], 5.8, STEEL)
            q = math.hypot(b[0] - a[0], b[1] - a[1]) or 1; u = ((b[0] - a[0]) / q, (b[1] - a[1]) / q)
            c1 = (b[0] - u[0] * 9, b[1] - u[1] * 9); self.limb(c1, (c1[0] + u[0] * 3, c1[1] + u[1] * 3), 7, 7, GOLD)

        if g['shield'] and not g.get('shield_last'): shield(*g['shield'])
        item = g['item']
        if elbow and item != 'planted': fore(elbow, hand)
        if item == 'sword': sword(*hand, g['angle']); fist(*hand)
        elif item == 'open': fist(*hand, open_=True, up=g.get('up', True))
        elif item == 'fist': fist(*hand)
        elif item == 'lens':
            self.T = upper; t = math.radians(g['angle']); d = (math.sin(t), -math.cos(t)); c0 = (hand[0] + d[0] * 25, hand[1] + d[1] * 25)
            self.limb(hand, (hand[0] + d[0] * 14, hand[1] + d[1] * 14), 2.6, 2.6, LEATH)
            r = 14 if not S else 15; self.ball(*c0, r, GOLD); m = self.mask([c0] * 2, r - (3.4 if not S else 4))
            for q in m: self.px[q] = h('9FD8FF')
            for x, y in m:
                if (x - 1, y) not in m or (x, y - 1) not in m: self.px[(x, y)] = h('4C86B8')
            x, y = self.cell(c0[0] - 3, c0[1] - 4); self.px[(x, y)] = self.px[(x + 1, y)] = self.px[(x, y + 1)] = WHITE
            fist(*hand)
        elif item == 'card':
            x, y = hand; m = P([(x - 13, y - 42), (x + 15, y - 42), (x + 15, y), (x - 13, y)], PAPER, 'flat', -1)
            x0, y0 = min(p[0] for p in m), min(p[1] for p in m); w = max(p[0] for p in m) - x0 + 1; hh = max(p[1] for p in m) - y0 + 1
            q = 4 if not S else 2; gx = (w - 2 * q) // 3 or 1; gy = max(1, (hh - (6 if not S else 3) - 3 * q) // 3)
            for j in range(3):       # six empty places of a team
                for i in range(2):
                    X, Y = x0 + gx + i * (q + gx), y0 + 2 + j * (q + 1 + (0 if S else 0))
                    for a in range(q):
                        for b in range(q):
                            if a in (0, q - 1) or b in (0, q - 1): self.px[(X + a, Y + b)] = BLUE[2]
            fist(*hand)
        elif item == 'planted':      # point down in front of him, both hands on the grip
            hx, hy = hand; fore(elbow, (hx - 7, hy)); fore((128 - elbow[0], elbow[1]), (hx + 7, hy)); sword(hx, hy, 0, True); fist(hx - 2.5, hy + 2); fist(hx + 2.5, hy - 5)
        if sa:
            fore(*sa); fist(*sa[1], open_=g.get('sa_open', False)) 
        if g['shield'] and g.get('shield_last'): shield(*g['shield'])

        # every pixel on the edge is outline
        px = {p: c for p, c in self.px.items() if 0 <= p[0] < self.n and 0 <= p[1] < self.n}
        near = ((1, 0), (-1, 0), (0, 1), (0, -1))
        for p, c in list(px.items()):
            if c == INK and any((p[0] + a, p[1] + b) not in px for a, b in near): px[p] = OUT
        for p, c in list(px.items()):
            if c not in (OUT, INK):
                for a, b in near:
                    q = (p[0] + a, p[1] + b)
                    if q not in px and 0 <= q[0] < self.n and 0 <= q[1] < self.n: px[q] = OUT
        self.px = px; self.T = base
        for name, x, y, col in g['stamps']: self.stamp(name, x, y, col)
        im = Image.new('RGBA', (self.n, self.n), (0, 0, 0, 0))
        for (x, y), c in self.px.items():
            if 0 <= x < self.n and 0 <= y < self.n: im.putpixel((x, y), c + (255,))
        return im

    def stamp(self, name, x, y, col):
        """a small sign beside him, at x, y in 96ths of the picture"""
        x, y = round(x * self.n / 96), round(y * self.n / 96)
        if name == 'cloud':
            w = self.n / 96; pts = [(0, 7), (5, 7), (9, 5), (14, 6), (18, 8)]
            m = {(x + i, y + j) for i in range(int(22 * w)) for j in range(int(13 * w)) if any(math.hypot(i / w + .5 - a, j / w + .5 - b) < r for a, b, r in ((5, 8, 4.6), (11, 6, 5.6), (17, 8.4, 4.2)))}
            for p in m: self.px[p] = WHITE if p[1] - y < 6 * w else h('C6D3E4')
            for i in range(int(16 * w)):
                p = (x + int(3 * w) + i, y + int(12.5 * w) - int(i * .75)); self.px[p] = RED; self.px[(p[0] + 1, p[1])] = RED; m |= {p, (p[0] + 1, p[1])}
        else:
            rows = STAMPS[name][1 if self.small else 0]
            m = {(x + i, y + j) for j, r in enumerate(rows) for i, q in enumerate(r) if q == '#'}
            for p in m: self.px[p] = col
            if name == 'drop': self.px[min(m, key=lambda p: (-p[1], p[0]))] = WHITE
        for a, b in list(m):
            for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (a + i, b + j) not in m and 0 <= a + i < self.n and 0 <= b + j < self.n: self.px[(a + i, b + j)] = OUT


def poses():
    """every pose's frames; frame 0 is the still one"""
    Y, B, R, W = YELLOW, SKY, RED, WHITE
    breath = [0, 1.7, 1.7, 0]
    raised = dict(hand=(18, 66), elbow=(34, 80))
    rest = dict(item='planted', hand=(64, 88), elbow=(34, 80), shield=None)
    p = {}
    p['Idle'] = [dict(body=b, rain=i, glint=g) for i, (b, g) in enumerate(zip(breath, (None, None, 116, 128)))]
    p['Happy'] = [dict(eyes='^^', light='bright', feet=(f, f), body=b, head=t, sway=s, stamps=[('*', *a, Y), ('+', *c, Y)])
                  for f, b, t, s, a, c in ((5, -2, -5, 6, (4, 4), (88, 30)), (0, 2, 0, 0, (2, 8), (90, 24)), (5, -2, 5, -6, (6, 2), (86, 34)))]
    p['Thinking'] = [dict(item='fist', hand=(50, 54), elbow=(34, 76), head=t, look=-1.5, eyes='1-' if i else '10', rain=i, stamps=[('dot', 6 + 8 * j, 14 - 4 * j if i else 10, Y) for j in range(2 + i)]) for i, t in enumerate((6, 8))]
    p['Sleeping'] = [dict(rest, body=6 + i, head=13, hy=4, hx=3, eyes='--', light='off', rain=i, stamps=[('z', 18, 16, B)] + ([('Z', 6, 3, B)] if i else [])) for i in range(2)]
    p['Error'] = [dict(hand=(20, 94), elbow=(33, 82), angle=-172, body=2, head=8 + i * 3, hy=2, eyes='xx', light='red', rain=i, stamps=[('!', 10, 12 + i * 2, R)]) for i in range(2)]
    cele = ((0, -6, 18, 4), (7, 5, 24, -4), (0, 6, 14, 6), (7, -5, 24, -6)); bits = ((3, 6, R), (14, 1, Y), (88, 8, B), (78, 2, R), (91, 26, Y), (2, 26, B), (70, 6, h('2EB87A')))
    p['Celebrating'] = [dict(raised, angle=-a, light='bright', eyes='^^', feet=(f, f), head=t, sway=s, shield=(100, 58), tilt=12, rain=i, stamps=[('dot', x + (i % 2) * 2, (y + 9 * i) % 36, c) for x, y, c in bits]) for i, (f, t, a, s) in enumerate(cele)]
    p['Searching'] = [dict(item='lens', hand=(22, 72), elbow=(33, 86), angle=a, look=l, hx=l * .8, light='on', eye_light='bright', rain=i, stamps=[('+', 6, 6, Y)] if i == 3 else []) for i, (a, l) in enumerate(((0, 0), (-10, -3), (0, 0), (10, 3)))]
    p['NoResults'] = [dict(item='lens', hand=(18, 98), elbow=(31, 82), angle=185, head=t, look=l, body=1, eyes='--' if i == 1 else '10', stamps=[('?', 9, 8 - 2 * (i % 2), Y)]) for i, (t, l) in enumerate(((7, 0), (4, -3), (9, 3)))]
    p['Offline'] = [dict(rest, body=2, head=5, hy=1, eyes='__', light='off', stamps=[('cloud', 2 + 2 * i, 6, W)]) for i in range(2)]
    p['NoTeams'] = [dict(item='card', hand=(17, 74 - 2 * i), elbow=(33, 86), look=-2, head=-3 * i, eyes='10', rain=i) for i in range(2)]
    p['Wave'] = [dict(item='open', hand=(x, y), elbow=(24, 64), eyes='^^', head=t, body=b, sway=t) for x, y, t, b in ((8, 38, -4, 0), (22, 33, 1, 1), (7, 39, -5, 2), (24, 34, 2, 1.7))]
    p['Surprised'] = [dict(eyes='OO', light='bright', feet=(f, f), body=b, hand=(16, 84), elbow=(32, 82), angle=-8, sway=8 - 8 * i, shield=(102, 72), tilt=-6, stamps=[('!', 28, 3 + i, Y)]) for i, (f, b) in enumerate(((8, -2), (0, 1)))]
    p['Proud'] = [dict(rest, body=-1, head=-3, hy=-1, light='bright', eyes='10', sway=4 * (i - 1), rain=i, stamps=[(k, *a, Y), ('+', *c, Y)]) for i, (k, a, c) in enumerate((('*', (8, 10), (86, 44)), ('+', (10, 12), (84, 40)), ('*', (86, 46), (8, 24))))]
    p['Worried'] = [dict(shield=(66, 57), shield_last=True, hand=(27, 86), elbow=(35, 84), angle=-24, head=5, hy=3, body=3 + i, look=2 - 4 * i, eyes='10', stamps=[('drop', 26, 6 + 5 * i, B)]) for i in range(2)]
    p['Cheering'] = [dict(hand=hd, elbow=(33, 80), angle=-a, light='bright', eyes='^^', feet=f, head=t, sway=s, rain=i, shield=(101, sy), tilt=10, stamps=[('*' if i % 2 else '+', 88, 6 + 4 * (i % 2), Y)])
                     for i, (hd, a, f, t, s, sy) in enumerate((((17, 74), 16, (0, 0), -6, 5, 64), ((21, 72), 4, (7, 7), 0, -5, 52), ((17, 73), 22, (0, 0), 6, 5, 64), ((21, 72), 9, (7, 7), 0, -5, 52)))]
    p['Confused'] = [dict(item='open', up=True, hand=(42 + i % 2 * 2, 32), elbow=(24, 54), head=t, hx=4, eyes='01' if i == 1 else '10', body=1, stamps=[('?', 4, 3 + 2 * (i % 2), Y)]) for i, t in enumerate((10, 7, 13))]
    p['Yawn'] = [dict(item='open', up=True, hand=(57, 60 - i), elbow=(36, 78), head=t, body=b, eyes='--', light='off', eye_light='on', stamps=[('z' if i < 2 else 'Z', 16 - 4 * i, 18 - 6 * i, B)]) for i, (t, b) in enumerate(((-6, 0), (-9, -1), (4, 2)))]
    p['Determined'] = [dict(hand=(28, 88), elbow=(36, 80), angle=a, lean=-3, head=-4, hy=2, eyes='\\/', light=l, sway=s, body=1, feet=(0, 0), rain=i) for i, (a, l, s) in enumerate(((-22, 'on', 12), (-26, 'bright', 16), (-24, 'bright', 9)))]
    p['Walking'] = [dict(right=True, lean=4, look=3, hx=2, hand=(24, 80), elbow=(35, 84), angle=-28, sway=s, body=b, stride=st, feet=f, rain=i) for i, (b, st, f, s) in enumerate(((0, 8, (6, 0), -12), (1.7, 0, (0, 0), -8), (0, -8, (0, 6), -12), (1, 1, (0, 1), -9)))]
    return p


def strip(name, frames, grid):
    im = Image.new('RGBA', (grid * len(frames), grid), (0, 0, 0, 0))
    for i, f in enumerate(frames): im.paste(Knight(grid).draw(**f), (i * grid, 0))
    return im


def indexed(im):
    cols = sorted(set(im.get_flattened_data())); assert len(cols) <= 256, len(cols); at = {c: i for i, c in enumerate(cols)}
    out = Image.new('P', im.size); out.putpalette([v for c in cols for v in c[:3]]); out.putdata([at[c] for c in im.get_flattened_data()])
    return out, at.get((0, 0, 0, 0), 0)


def main():
    here = os.path.dirname(os.path.abspath(__file__)); assets = os.path.join(here, '..', '..', 'app', 'src', 'main', 'assets', 'mascot')
    os.makedirs(assets, exist_ok=True); all_ = poses(); strips = {}
    for name, fr in all_.items():
        for grid in (96, 64):
            im = strips[name, grid] = strip(name, fr, grid); p, clear = indexed(im)
            p.save(os.path.join(assets, '%s_%d.png' % (name.lower(), grid)), transparency=clear, optimize=True)
    if len(sys.argv) > 2 and sys.argv[1] == 'sheet': sheet(strips, sys.argv[2])


def sheet(strips, out, k=2):
    from PIL import ImageFont
    names = sorted({n for n, _ in strips}, key=list(poses()).index); cell = 96 * k; w = 100 + 4 * cell + 4 * 128 + 30
    font = ImageFont.load_default(16); cols = 2; rows = math.ceil(len(names) / cols)
    im = Image.new('RGB', (w * cols * 1, rows * (cell + 10) * 2)); d = ImageDraw.Draw(im)
    for t, (bg, fg) in enumerate(((h('F7EFDD'), h('1A1D40')), (h('14172E'), h('F7EFDD')))):
        top = t * rows * (cell + 10); d.rectangle([0, top, im.width, top + rows * (cell + 10)], fill=bg)
        for i, n in enumerate(names):
            x, y = (i // rows) * w, top + (i % rows) * (cell + 10) + 5; d.text((x + 6, y + 80), n, fill=fg, font=font)
            for grid, x0 in ((96, x + 100), (64, x + 110 + 4 * cell)):
                s = strips[n, grid].copy()
                if t: s.putdata([(0x3A, 0x3C, 0x48, 255) if c[:3] == OUT and c[3] else c for c in s.get_flattened_data()])
                s = s.resize((s.width * k, s.height * k), 0); im.paste(s, (x0, y + (cell - s.height)), s)
    im.save(out)


if __name__ == '__main__': main()

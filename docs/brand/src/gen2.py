"""Round 2 authoring tool: draws the concept grids with simple primitives and writes them as text
grids (mascots.txt, icons.txt). The text files are the source of truth for render2.py.
Run: python gen2.py
"""
import os, math

HERE = os.path.dirname(os.path.abspath(__file__))


class Grid:
    def __init__(self, w, h, fill='.'):
        self.w, self.h = w, h
        self.g = [[fill] * w for _ in range(h)]

    def copy(self):
        n = Grid(self.w, self.h)
        n.g = [r[:] for r in self.g]
        return n

    def get(self, x, y):
        return self.g[y][x] if 0 <= x < self.w and 0 <= y < self.h else '.'

    def set(self, x, y, c, only=None):
        if 0 <= x < self.w and 0 <= y < self.h and (only is None or self.g[y][x] in only):
            self.g[y][x] = c

    def pts(self, c, pts, only=None, mirror=False):
        for x, y in pts:
            self.set(x, y, c, only)
            if mirror:
                self.set(self.w - 1 - x, y, c, only)

    def rect(self, c, x0, y0, x1, y1, only=None, mirror=False):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c, only)
                if mirror:
                    self.set(self.w - 1 - x, y, c, only)

    def ellipse(self, c, cx, cy, rx, ry, only=None, mirror=False, rows=None):
        for y in range(self.h):
            if rows and not (rows[0] <= y <= rows[1]):
                continue
            for x in range(self.w):
                if ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / ry) ** 2 <= 1.0:
                    self.set(x, y, c, only)
                    if mirror:
                        self.set(self.w - 1 - x, y, c, only)

    def poly(self, c, P, only=None, mirror=False):
        for y in range(self.h):
            for x in range(self.w):
                px, py = x + .5, y + .5
                ins = False
                j = len(P) - 1
                for i in range(len(P)):
                    xi, yi = P[i]; xj, yj = P[j]
                    if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
                        ins = not ins
                    j = i
                if ins:
                    self.set(x, y, c, only)
                    if mirror:
                        self.set(self.w - 1 - x, y, c, only)

    def line(self, c, x0, y0, x1, y1, only=None):
        n = int(round(max(abs(x1 - x0), abs(y1 - y0), 1)))
        for i in range(n + 1):
            self.set(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c, only)

    def outline(self, ink='K', diag=False):
        add = []
        for y in range(self.h):
            for x in range(self.w):
                if self.g[y][x] != '.':
                    continue
                nb = [(1, 0), (-1, 0), (0, 1), (0, -1)]
                if diag:
                    nb += [(1, 1), (-1, -1), (1, -1), (-1, 1)]
                if any(self.get(x + dx, y + dy) not in '.' for dx, dy in nb):
                    add.append((x, y))
        for x, y in add:
            self.g[y][x] = ink

    def shift(self, dx, dy):
        n = Grid(self.w, self.h)
        for y in range(self.h):
            for x in range(self.w):
                n.set(x + dx, y + dy, self.g[y][x])
        self.g = n.g

    def rows(self):
        return [''.join(r) for r in self.g]


# ---------------------------------------------------------------- shared marks
def sparkle(g, x, y, c='G', big=False):
    g.pts(c, [(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], only='.')
    if big:
        g.pts(c, [(x - 2, y), (x + 2, y), (x, y - 2), (x, y + 2)], only='.')


def eyes_dot(g, xs, y, h=3, hl=None, w=2):
    for x in xs:
        g.rect('K', x, y, x + w - 1, y + h - 1)
        if hl:
            g.set(x, y, hl)


def eyes_happy(g, xs, y):
    for x in xs:
        g.pts('K', [(x, y + 1), (x + 1, y), (x + 2, y), (x + 3, y + 1)])


def eyes_x(g, xs, y, c='K'):
    for x in xs:
        g.pts(c, [(x, y), (x + 2, y), (x + 1, y + 1), (x, y + 2), (x + 2, y + 2)])


def sweat(g, x, y, fill):
    """Drop, top at (x, y)."""
    g.pts(fill, [(x, y + 1), (x - 1, y + 2), (x, y + 2), (x + 1, y + 2), (x - 1, y + 3), (x, y + 3), (x + 1, y + 3)], only='.')
    g.pts('K', [(x, y), (x - 1, y + 1), (x + 1, y + 1), (x - 2, y + 2), (x + 2, y + 2), (x - 2, y + 3), (x + 2, y + 3),
                (x - 1, y + 4), (x, y + 4), (x + 1, y + 4)], only='.')


def qmark(g, x, y, c='K'):
    g.pts(c, [(x, y), (x + 1, y), (x + 2, y), (x + 3, y + 1), (x + 3, y + 2), (x + 2, y + 3), (x + 1, y + 4), (x + 1, y + 6)], only='.')
    g.pts(c, [(x - 1, y + 1)], only='.')


def dots(g, x, y, c='K'):
    g.pts(c, [(x, y), (x + 2, y), (x + 4, y)], only='.')


# ---------------------------------------------------------------- mascots (32x32)
INK = '2A1F35'
RIM = '8A8FC4'   # light outline colour; render2.py swaps outer ink to it on dark backgrounds


def lampwing():
    """Beacon owl: the head is a lighthouse lamp room under a one-spike roof cap."""
    pal = {'K': INK, 'B': '3E6FB0', 'D': '223F73', 'C': 'FFF4D8', 'G': 'FFC83D', 'Y': 'FFE38A', 'O': 'C99418', 'L': RIM}

    def base(pose):
        g = Grid(32, 32)
        lit = pose != 'error'
        # beams (drawn first so they get outlined)
        if pose == 'happy':
            g.poly('Y', [(10, 10), (4, 7), (4, 14)]); g.poly('Y', [(22, 10), (28, 7), (28, 14)])
        if pose == 'think':
            g.poly('Y', [(21, 9.5), (31.5, 5), (31.5, 15.5), (21, 12.5)])
        g.poly('D', [(16, 1.5), (24.5, 7.5), (7.5, 7.5)])          # roof cap
        tip = [(8, 7.5), (4.5, 5), (5, 3.5), (11, 5.5)] if pose != 'error' else [(8, 7.5), (4, 9), (4, 7.5), (11, 5.5)]
        g.poly('D', tip, mirror=True)                                # eave tips flick up like ear tufts
        g.rect('G', 15, 0, 16, 1)                                    # finial
        g.rect('Y' if lit else 'D', 10, 7, 21, 13)                   # lamp room
        g.rect('D', 8, 14, 23, 15)                                   # gallery collar
        if pose == 'happy':
            g.poly('D', [(2, 12), (8, 16), (9, 23), (4, 21)], mirror=True)
        elif pose == 'error':
            g.ellipse('D', 7, 24, 3, 5, mirror=True)
        else:
            g.ellipse('D', 6.5, 22.5, 3, 5.5, mirror=True)
        g.ellipse('B', 16, 22.5, 9.5, 7)                             # body
        g.ellipse('C', 16, 24.5, 5.5, 4.8)                           # belly
        g.rect('G', 11, 30, 13, 30, mirror=True)                     # feet
        g.outline()
        g.rect('K', 10, 7, 21, 7)                                    # lamp frame
        g.rect('K', 10, 8, 10, 13); g.rect('K', 21, 8, 21, 13); g.rect('K', 15, 8, 16, 13)
        if lit:
            g.rect('G', 11, 13, 20, 13, only='Y')                    # lower glass warmer
        g.rect('K', 8, 16, 23, 16, only='B')                         # collar underside
        g.pts('K', [(9, 14), (12, 14), (19, 14), (22, 14)])          # gallery rail posts
        g.pts('G', [(15, 14), (16, 14), (15, 15), (16, 15)]); g.pts('O', [(15, 16), (16, 16)])  # beak
        g.pts('K', [(11, 31), (13, 31), (18, 31), (20, 31)])
        return g

    idle = base('idle')
    eyes_dot(idle, (12, 18), 9, hl='C')
    happy = base('happy')
    eyes_happy(happy, (11, 17), 10)
    sparkle(happy, 3, 3, big=True); sparkle(happy, 28, 3)
    err = base('error')
    eyes_x(err, (11, 18), 9, c='Y')
    sweat(err, 26, 8, 'C')
    think = base('think')
    think.rect('K', 13, 10, 14, 11); think.rect('K', 19, 10, 20, 11)        # glancing right
    think.rect('K', 11, 9, 14, 9); think.rect('K', 17, 9, 20, 9)            # narrowed lids
    return dict(id='lampwing', name='Lampwing (beacon owl)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


def wick():
    """Lantern keeper: hooded scout with a mood lantern."""
    pal = {'K': INK, 'N': '3A4C88', 'M': '24305C', 'C': 'FFF4D8', 'G': 'FFC83D', 'Y': 'FFE38A', 'P': 'FF86B0', 'L': RIM}

    def lantern(g, x, y, glass, glow):
        """6-wide lantern, (x, y) = top-left of its cap; ring handle above; own outline."""
        t = Grid(32, 32)
        t.rect('M', x + 1, y, x + 4, y)
        t.rect('M', x, y + 1, x + 5, y + 1)
        t.rect(glass, x, y + 2, x + 5, y + 6)
        t.rect('M', x, y + 7, x + 5, y + 7)
        t.outline()
        t.pts('K', [(x + 2, y - 2), (x + 3, y - 2)])
        t.rect(glow, x + 2, y + 3, x + 3, y + 5)
        t.pts('K', [(x, y + 4), (x + 5, y + 4)])
        for yy in range(32):
            for xx in range(32):
                if t.g[yy][xx] != '.':
                    g.g[yy][xx] = t.g[yy][xx]

    def base(pose):
        g = Grid(32, 32)
        if pose == 'happy':
            g.poly('N', [(11, 7), (16, 5.5), (12, 0.5), (9, 1.5)])     # hood tip perks up
        else:
            g.poly('N', [(9, 9), (13, 5.5), (6, 2.5), (3.5, 4.5)])     # floppy hood tip
        g.ellipse('N', 15.5, 12.5, 8.5, 8)                            # hood
        g.poly('N', [(8.5, 16), (22.5, 16), (25, 28), (6, 28)])       # cloak
        g.rect('M', 10, 29, 13, 29); g.rect('M', 18, 29, 21, 29)      # feet
        # arm towards lantern
        if pose == 'idle':
            g.rect('N', 22, 19, 25, 21)
        elif pose == 'happy':
            g.poly('N', [(21, 18), (24, 13), (27, 14), (24, 20)])
        elif pose == 'think':
            g.poly('N', [(21, 18), (23, 12), (26, 12), (24, 19)])
        else:
            g.rect('N', 22, 21, 24, 24)
        g.outline()
        g.ellipse('M', 15.5, 12.5, 6.6, 5.8, only='N')                # hood shadow
        g.ellipse('C', 15.5, 13.8, 5.4, 4.6)                          # face
        g.rect('G', 7, 27, 24, 27, only='N')                          # hem trim
        g.pts('G', [(15, 18), (16, 18)])                              # clasp
        g.pts('M', [(12, 22), (12, 23), (12, 24), (19, 22), (19, 23), (19, 24)], only='N')  # folds
        if pose == 'happy':
            g.pts('G', [(12, 0), (12, 1)])
        else:
            g.pts('G', [(3, 4), (3, 5), (4, 5)])                      # tassel
        return g

    idle = base('idle')
    eyes_dot(idle, (12, 18), 12)
    idle.pts('P', [(11, 15), (20, 15)]); idle.pts('K', [(15, 16), (16, 16)])
    lantern(idle, 25, 20, 'G', 'Y'); idle.pts('Y', [(23, 24), (23, 27)], only='.')

    happy = base('happy')
    eyes_happy(happy, (11, 17), 12)
    happy.pts('P', [(11, 15), (20, 15)]); happy.pts('K', [(14, 16), (15, 17), (16, 17), (17, 16)])
    lantern(happy, 25, 6, 'Y', 'C')
    for x, y in [(23, 8), (23, 11), (24, 15), (27, 16), (30, 15)]:
        happy.set(x, y, 'Y', only='.')
    sparkle(happy, 30, 3, big=True); sparkle(happy, 4, 10)

    err = base('error')
    eyes_x(err, (11, 18), 12)
    err.pts('K', [(14, 17), (15, 16), (16, 16), (17, 17)])
    lantern(err, 24, 23, 'P', 'C')
    sweat(err, 4, 9, 'C')

    think = base('think')
    think.rect('K', 13, 13, 14, 14); think.rect('K', 19, 13, 20, 14)   # peering right
    think.rect('M', 11, 12, 14, 12, only='C'); think.rect('M', 17, 12, 20, 12, only='C')
    think.pts('K', [(16, 16), (17, 16)])
    lantern(think, 24, 5, 'Y', 'C')
    for x, y in [(22, 6), (22, 9), (22, 12), (25, 15), (29, 15)]:
        think.set(x, y, 'Y', only='.')
    return dict(id='wick', name='Wick (lantern keeper)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


def lookout():
    """Stilt watchtower: a little lookout hut that walks on its stilts and carries a spyglass."""
    pal = {'K': INK, 'C': 'FFF4D8', 'T': '2EC4B6', 'D': '1A857B', 'G': 'FFC83D', 'O': 'C99418', 'Y': 'FFE38A', 'L': RIM}

    def base(pose):
        g = Grid(32, 32)
        lit = pose != 'error'
        if pose == 'happy':
            g.rect('Y', 11, 1, 13, 1); g.rect('Y', 18, 1, 20, 1)
        g.rect('Y' if lit else 'O', 15, 0, 16, 2)                      # roof lamp
        g.poly('G', [(16, 2.5), (26.5, 9.5), (5.5, 9.5)])              # roof
        g.rect('C', 8, 10, 23, 19)                                     # cabin
        g.rect('T', 6, 20, 25, 21)                                     # balcony
        if pose == 'error':                                            # one stilt buckled
            g.poly('D', [(9, 22), (12, 22), (9, 30), (6, 30)])
            g.poly('D', [(19, 22), (22, 22), (19, 26), (22, 30), (19, 30), (16, 26)])
        elif pose == 'happy':                                          # stilts splayed mid-hop
            g.poly('D', [(9, 22), (12, 22), (7, 29), (4, 29)])
            g.poly('D', [(19, 22), (22, 22), (27, 29), (24, 29)])
        else:
            g.poly('D', [(9, 22), (12, 22), (9.5, 30), (6.5, 30)])
            g.poly('D', [(19, 22), (22, 22), (24.5, 30), (21.5, 30)])
        if pose == 'think':                                            # spyglass out of the window
            g.rect('G', 22, 13, 27, 15); g.rect('G', 28, 12, 30, 16)
        g.outline()
        g.poly('O', [(16, 4.5), (26.5, 9.5), (16, 9.5)], only='G')    # roof shade
        g.rect('K', 6, 10, 25, 10, only='.CG'); g.rect('K', 7, 10, 24, 10)
        g.rect('D', 6, 21, 25, 21, only='T')
        g.pts('K', [(9, 20), (13, 20), (18, 20), (22, 20)])            # rail posts
        g.rect('T', 8, 11, 9, 18, only='C'); g.rect('T', 22, 11, 23, 18, only='C')  # shutters
        if pose != 'error' and pose != 'happy':
            g.line('O', 10, 26, 20, 26)                                # brace
            g.outline()
        if pose == 'think':
            g.rect('O', 22, 15, 27, 15, only='G'); g.rect('Y', 30, 13, 30, 15)
            g.rect('K', 27, 12, 27, 16)
        return g

    idle = base('idle')
    eyes_dot(idle, (12, 18), 13)
    idle.pts('K', [(15, 17), (16, 17)])
    happy = base('happy')
    happy.shift(0, -1)
    eyes_happy(happy, (11, 17), 13)
    happy.pts('K', [(14, 16), (15, 17), (16, 17), (17, 16)])
    sparkle(happy, 4, 4, big=True); sparkle(happy, 28, 5)
    err = base('error')
    eyes_x(err, (11, 18), 13)
    err.pts('K', [(14, 18), (15, 17), (16, 17), (17, 18)])
    sweat(err, 28, 10, 'C')
    think = base('think')
    think.rect('K', 11, 15, 14, 15)                                    # one eye squints shut
    think.rect('K', 18, 13, 19, 15)
    think.pts('K', [(15, 18), (16, 18)])
    return dict(id='lookout', name='Lookout (stilt watchtower)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


def glim():
    """Firefly guide: hovering bug whose faceted lantern abdomen reads the field."""
    pal = {'K': INK, 'U': '4B3F72', 'P': 'FF86B0', 'C': 'FFF4D8', 'G': 'FFC83D', 'Y': 'FFE38A', 'O': 'C99418', 'L': RIM}

    def base(pose):
        g = Grid(32, 32)
        lit = pose != 'error'
        if pose == 'error':
            g.poly('C', [(11, 14), (3, 17), (3, 20), (11, 17)], mirror=True)      # wings droop
        elif pose == 'happy':
            g.poly('C', [(11, 12), (4, 3), (2, 6), (10, 15)], mirror=True)
        else:
            g.poly('C', [(11, 13), (2, 7), (1.5, 10.5), (10, 16)], mirror=True)   # leaf wings, angled up
        g.ellipse('U', 16, 11.5, 6.5, 5.5)                             # head
        g.ellipse('U', 16, 19.5, 4.5, 3.5)                             # thorax + upper abdomen
        tip = [(12, 22), (20, 22), (22, 25), (20, 30), (12, 30), (10, 25)]
        g.poly('G' if lit else 'U', tip)                               # glowing tail lamp
        g.outline()
        if pose == 'think':
            g.pts('K', [(13, 5), (12, 4), (11, 3), (10, 2), (9, 2), (18, 5), (19, 4), (20, 4), (21, 4), (22, 5)], only='.')
            g.pts('G', [(8, 2), (23, 6)])
        else:
            g.pts('K', [(13, 5), (12, 4), (11, 3), (11, 2), (10, 1)], only='.', mirror=True)
            g.pts('G' if lit else 'O', [(9, 1)], mirror=True)
        g.ellipse('P', 16, 9, 6, 3.6, only='U', rows=(5, 9))           # head cap
        g.rect('K', 10, 10, 21, 10, only='U')
        g.pts('C', [(13, 7), (14, 6)], only='P')
        g.rect('K', 10, 22, 21, 22)                                    # lamp collar
        if lit:
            g.ellipse('Y', 16, 26, 3.5, 3.2, only='G')
            g.rect('C', 15, 25, 16, 26)
            g.pts('O', [(20, 29), (21, 27), (21, 28), (19, 29)], only='G')
        else:
            g.pts('O', [(20, 29), (21, 27), (21, 28), (19, 29), (17, 25), (18, 26)], only='U')
        g.pts('U', [(5, 9), (6, 10)], only='C', mirror=True)          # wing vein
        return g

    idle = base('idle')
    eyes_dot(idle, (12, 18), 11, h=3, hl='C')
    idle.pts('Y', [(8, 25), (23, 25), (9, 29), (22, 29)], only='.')
    happy = base('happy')
    eyes_happy(happy, (11, 17), 12)
    for x, y in [(7, 24), (24, 24), (6, 28), (25, 28), (9, 31), (22, 31), (16, 31)]:
        happy.set(x, y, 'Y', only='.')
    sparkle(happy, 27, 13); sparkle(happy, 4, 14)
    err = base('error')
    eyes_x(err, (11, 18), 11, c='C')
    sweat(err, 26, 4, 'C')
    think = base('think')
    think.rect('K', 14, 12, 15, 13); think.rect('K', 20, 12, 21, 13)    # looking down-right
    for x, y in [(23, 28), (25, 29), (27, 30), (24, 31), (26, 31), (29, 31), (28, 29)]:
        think.set(x, y, 'Y', only='.')
    return dict(id='glim', name='Glim (firefly guide)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


def polaris():
    """Star-chart tortoise: shell is a night sky; it joins the stars into a rising line."""
    pal = {'K': INK, 'N': '2E4278', 'G': 'FFC83D', 'Y': 'FFE38A', 'C': 'FFF4D8', 'S': 'E2CFA0', 'P': 'FF86B0', 'L': RIM}
    stars = [(6, 17), (10, 13), (14, 15), (18, 10)]

    def base(pose):
        g = Grid(32, 32)
        hx, hy = (24.5, 13) if pose == 'think' else (25, 15.5)
        if pose == 'error':
            hx, hy = 23, 17
        g.ellipse('N', 13, 20, 11.5, 11, rows=(0, 19))                 # shell dome
        g.rect('C', 19, 15, 23, 22)                                    # neck
        g.ellipse('C', hx, hy, 5, 4.6)                                 # head
        g.rect('G', 1, 20, 24, 21)                                     # shell rim
        if pose == 'happy':
            g.rect('C', 3, 22, 7, 24); g.rect('C', 18, 22, 22, 24)
        else:
            g.rect('C', 4, 22, 8, 27); g.rect('C', 17, 22, 21, 27)       # legs
            g.rect('S', 4, 27, 8, 27); g.rect('S', 17, 27, 21, 27)
        g.rect('S', 9, 22, 16, 23)                                     # belly shade
        g.outline()
        g.rect('K', 2, 19, 23, 19, only='N'); g.rect('K', 2, 19, 18, 19)
        g.rect('S', 1, 21, 24, 21, only='G'); g.pts('O' if False else 'S', [])
        # stars: dim when error, connected when thinking
        if pose == 'think':
            for (x0, y0), (x1, y1) in zip(stars, stars[1:]):
                g.line('Y', x0, y0, x1, y1, only='N')
        for x, y in stars:
            col = 'S' if pose == 'error' else 'G'
            g.pts(col, [(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], only='NY')
            if pose != 'error':
                g.set(x, y, 'Y')
        g.pts('Y', [(5, 12), (21, 14), (13, 7)], only='N')
        return g, int(hx), int(hy)

    idle, hx, hy = base('idle')
    eyes_dot(idle, (hx - 2, hx + 2), hy - 2, h=3)
    idle.pts('P', [(hx - 3, hy + 1), (hx + 4, hy + 1)]); idle.pts('K', [(hx, hy + 2), (hx + 1, hy + 2)])
    happy, hx, hy = base('happy')
    happy.shift(0, -2)
    hy -= 2
    eyes_happy(happy, (hx - 3, hx + 1), hy - 2)
    happy.pts('P', [(hx - 3, hy + 1), (hx + 4, hy + 1)]); happy.pts('K', [(hx - 1, hy + 1), (hx, hy + 2), (hx + 1, hy + 2), (hx + 2, hy + 1)])
    sparkle(happy, 3, 3, big=True); sparkle(happy, 23, 3, big=True); sparkle(happy, 29, 24)
    err, hx, hy = base('error')
    eyes_x(err, (hx - 4, hx + 1), hy - 2)
    err.pts('K', [(hx - 1, hy + 3), (hx, hy + 2), (hx + 1, hy + 2), (hx + 2, hy + 3)])
    sweat(err, 28, 9, 'C')
    think, hx, hy = base('think')
    think.rect('K', hx - 1, hy - 3, hx, hy - 2); think.rect('K', hx + 3, hy - 3, hx + 4, hy - 2)   # looking up
    think.pts('K', [(hx + 1, hy + 2), (hx + 2, hy + 2)])
    sparkle(think, 27, 3, c='Y', big=True)
    return dict(id='polaris', name='Polaris (star-chart tortoise)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


def kip():
    """Tactician: a kiwi night scout in a field cap with a headlamp."""
    pal = {'K': INK, 'R': 'A86A4E', 'Q': '744434', 'N': '33447C', 'G': 'FFC83D', 'Y': 'FFE38A', 'S': 'EAD6AA', 'L': RIM}

    def base(pose):
        g = Grid(32, 32)
        lit = pose != 'error'
        if pose == 'think':
            g.poly('Y', [(24, 6.5), (31.5, 2), (31.5, 12), (24, 8.5)])
        g.ellipse('R', 12.5, 20.5, 10, 8.5)                            # body
        g.ellipse('R', 19, 12.5, 6, 5.5)                               # head
        g.poly('S', [(23, 14.5), (25.8, 14.5), (30.8, 24), (29.8, 25.2)])  # long straight beak, tapering
        if pose == 'happy':
            g.rect('S', 8, 29, 8, 30); g.rect('S', 15, 29, 15, 30)
        else:
            g.rect('S', 8, 29, 9, 30); g.rect('S', 15, 29, 16, 30)       # legs
        g.ellipse('N', 19, 9.5, 6.3, 4, rows=(0, 9))                   # cap
        g.rect('N', 19, 9, 26, 10)                                     # brim
        g.rect('G' if lit else 'Q', 22, 5, 24, 7)                      # headlamp
        g.outline()
        if lit:
            g.set(23, 6, 'Y')
        g.rect('K', 13, 11, 25, 11, only='R')
        g.rect('N', 14, 17, 22, 18, only='R')                          # scout scarf round the neck
        g.pts('N', [(13, 18), (12, 19), (13, 19), (11, 20), (12, 20)], only='R')   # scarf tail
        g.pts('G', [(19, 17), (19, 18)], only='N')                     # scarf pin
        g.pts('Q', [(14, 25), (15, 26), (16, 25), (18, 22), (19, 23), (20, 22), (7, 25), (8, 26), (9, 25)], only='R')
        g.pts('Q', [(22, 15), (22, 16)], only='R')
        g.pts('K', [(7, 31), (9, 31), (14, 31), (16, 31)], only='.')
        return g

    idle = base('idle')
    eyes_dot(idle, (17, 21), 12, h=3, hl='Y')
    happy = base('happy')
    happy.shift(0, -1)
    eyes_happy(happy, (16, 20), 12)
    for x, y in [(26, 4), (27, 6), (20, 2)]:
        happy.set(x, y, 'Y', only='.')
    sparkle(happy, 4, 6, big=True); sparkle(happy, 29, 10)
    err = base('error')
    eyes_x(err, (16, 20), 12)
    sweat(err, 6, 5, 'S')
    think = base('think')
    think.rect('K', 17, 13, 18, 13); think.rect('K', 21, 13, 22, 13)   # squint into the beam
    think.rect('K', 17, 12, 18, 12); think.rect('K', 21, 12, 22, 12)
    think.rect('R', 16, 12, 23, 12, only='R')
    think.pts('Y', [(29, 7), (27, 9), (30, 11)], only='Y')
    return dict(id='kip', name='Kip (kiwi night scout)', pal=pal, poses={'idle': idle, 'happy': happy, 'error': err, 'think': think})


# ---------------------------------------------------------------- icons (36x36 cells of 3 units; safe art cells 7..28)
def mono_from(fg, holes):
    m = Grid(36, 36)
    for y in range(36):
        for x in range(36):
            c = fg.g[y][x]
            if c != '.' and c not in holes:
                m.g[y][x] = 'M'
    return m


def icon_beacon():
    """Beacon sweep: a lighthouse throwing its beam across a gridded field at night."""
    pal = {'K': INK, 'N': '12163A', 'E': '1D2350', 'F': '0F5E66', 'H': '157A7F', 'C': 'FFF4D8', 'T': '2EC4B6',
           'G': 'FFC83D', 'Y': 'FFE38A', 'D': '1A857B', 'S': 'F2DFAE'}
    bg = Grid(36, 36, 'N')
    for (x, y) in [(9, 9), (25, 8), (20, 6), (28, 13), (7, 15), (13, 6)]:
        bg.set(x, y, 'E'); bg.set(x + 1, y, 'E'); bg.set(x, y + 1, 'E')
    bg.rect('F', 0, 24, 35, 35)                                        # field
    for x in range(-40, 80, 6):                                        # perspective grid
        bg.line('H', 18 + (x - 18) * 0.25, 24, x, 35, only='F')
    for y in (26, 29, 33):
        bg.rect('H', 0, y, 35, y, only='F')
    fg = Grid(36, 36)
    fg.poly('Y', [(16, 13), (28.5, 8.5), (28.5, 19.5), (16, 15)])      # beam
    fg.poly('S', [(16, 14), (28.5, 14.5), (28.5, 19.5), (16, 15)], only='Y')
    fg.poly('D', [(12.5, 8.5), (16.5, 12), (8.5, 12)])                 # cap
    fg.rect('G', 10, 12, 15, 15)                                       # lamp
    fg.rect('D', 9, 16, 16, 16)                                        # gallery
    fg.poly('C', [(10, 17), (16, 17), (17.5, 28), (8.5, 28)])          # tower
    fg.outline()
    fg.rect('K', 10, 12, 15, 12); fg.rect('K', 12, 13, 13, 15)
    fg.pts('Y', [(10, 13), (11, 13)])
    fg.rect('T', 0, 21, 35, 23, only='C')
    fg.rect('D', 11, 26, 14, 28, only='CT')
    fg.rect('K', 0, 20, 35, 20, only='C'); fg.rect('K', 0, 24, 35, 24, only='C')
    mono = mono_from(fg, holes='KYS')                                   # beam replaced by rays below
    for y0, y1 in ((13, 9), (14, 14), (15, 19)):                         # beam as three rays
        mono.line('M', 18, y0, 28, y1)
        mono.line('M', 18, y0, 28, y1 + (1 if y1 > 14 else -1 if y1 < 14 else 0))
    return dict(id='beacon-sweep', name='Beacon sweep', pal=pal, bg=bg, fg=fg, mono=mono)


def icon_lantern():
    """Lantern glow: a chunky voxel lantern with a flame, lit on deep teal with stepped glow rings."""
    pal = {'K': INK, 'A': '00566F', 'B': '0A6C83', 'J': '16829A', 'M': '24305C', 'G': 'FFC83D', 'Y': 'FFE38A',
           'C': 'FFF8E6', 'O': 'C99418', 'N': '3A4C88'}
    bg = Grid(36, 36, 'A')
    bg.ellipse('B', 18, 19, 15, 15)
    bg.ellipse('J', 18, 19, 10.5, 10.5)
    fg = Grid(36, 36)
    fg.rect('N', 16, 9, 19, 9)                                         # knob
    fg.poly('N', [(14, 10), (22, 10), (25.5, 13), (10.5, 13)])          # cap
    fg.rect('G', 12, 14, 22, 23)                                       # glass front
    fg.poly('O', [(23, 14), (25, 12.5), (25, 22.5), (23, 24)])          # glass side (voxel)
    fg.poly('N', [(11, 24), (25, 24), (25, 26), (23, 27), (13, 27), (11, 26)])   # base
    fg.outline()
    fg.pts('K', [(16, 7), (17, 7), (18, 7), (19, 7), (15, 8), (20, 8)])  # ring handle
    fg.rect('K', 14, 14, 14, 23); fg.rect('K', 20, 14, 20, 23); fg.rect('K', 23, 14, 23, 23)   # frame bars
    fg.rect('K', 11, 13, 25, 13, only='N')
    # flame in the centre pane
    fg.pts('Y', [(17, 15), (16, 16), (17, 16), (15, 17), (16, 17), (17, 17), (18, 17), (15, 18), (16, 18), (17, 18), (18, 18),
                 (15, 19), (16, 19), (17, 19), (18, 19), (15, 20), (16, 20), (17, 20), (18, 20), (16, 21), (17, 21)])
    fg.pts('C', [(16, 18), (17, 18), (16, 19), (17, 19), (16, 20)])
    fg.rect('Y', 12, 15, 12, 17, only='G'); fg.rect('Y', 21, 15, 21, 16, only='G')
    fg.rect('M', 12, 26, 24, 26, only='N'); fg.rect('M', 12, 12, 24, 12, only='N')
    mono = mono_from(fg, holes='KYC')
    return dict(id='lantern-glow', name='Lantern glow', pal=pal, bg=bg, fg=fg, mono=mono)


def icon_lampwing():
    """Lampwing badge: the beacon-owl's head and shoulders, front-on."""
    pal = {'K': INK, 'B': '3E6FB0', 'D': '223F73', 'C': 'FFF4D8', 'G': 'FFC83D', 'Y': 'FFE38A', 'O': 'C99418',
           'E': 'F3E5BF', 'W': 'FFFFFF'}
    bg = Grid(36, 36, 'C')
    for i in range(2, 36, 4):
        bg.rect('E', i, 0, i, 35); bg.rect('E', 0, i, 35, i)
    fg = Grid(36, 36)
    fg.poly('D', [(18, 8.5), (27, 14), (9, 14)])                        # roof
    fg.poly('D', [(10, 14), (8, 10), (12.5, 12)], mirror=True)          # tufted eaves
    fg.rect('G', 17, 8, 18, 8)                                         # finial
    fg.rect('Y', 11, 14, 24, 20)                                       # lamp room
    fg.rect('D', 9, 21, 26, 22)                                        # collar
    fg.ellipse('B', 18, 28, 8.6, 5.5, rows=(23, 27))                   # shoulders
    fg.ellipse('D', 10.5, 26, 2.5, 3.5, rows=(23, 27), mirror=True)
    fg.outline()
    fg.rect('K', 11, 14, 24, 14); fg.rect('K', 11, 15, 11, 20); fg.rect('K', 24, 15, 24, 20); fg.rect('K', 17, 15, 18, 20)
    fg.rect('G', 12, 20, 23, 20, only='Y')
    fg.rect('K', 13, 16, 15, 18); fg.rect('K', 20, 16, 22, 18); fg.pts('W', [(13, 16), (20, 16)])
    fg.rect('K', 9, 23, 26, 23, only='BD')
    fg.pts('G', [(17, 21), (18, 21), (17, 22), (18, 22)]); fg.pts('O', [(17, 23), (18, 23)])
    fg.ellipse('C', 18, 28, 4, 3, rows=(25, 27), only='B')
    mono = mono_from(fg, holes='')
    mono.rect('.', 13, 16, 15, 18); mono.rect('.', 20, 16, 22, 18)       # eyes
    mono.rect('.', 11, 14, 24, 14)                                       # roof / lamp seam
    mono.rect('.', 9, 23, 16, 23); mono.rect('.', 19, 23, 26, 23)        # collar seam, beak stays
    return dict(id='lampwing-badge', name='Lampwing badge', pal=pal, bg=bg, fg=fg, mono=mono)


def write():
    ms = [lampwing(), wick(), lookout(), glim(), polaris(), kip()]
    with open(os.path.join(HERE, 'mascots.txt'), 'w', encoding='utf-8') as f:
        f.write('# Round 2 mascots: 32x32 grids. "." is clear. Palette lines: letter=RRGGBB.\n'
                '# L is the light rim: render2.py swaps outer K pixels to L on dark backgrounds.\n')
        for m in ms:
            assert len(m['pal']) <= 8, (m['id'], len(m['pal']))
            f.write(f"\n@mascot {m['id']} | {m['name']}\n")
            for k, v in m['pal'].items():
                f.write(f"{k}={v}\n")
            for pose, g in m['poses'].items():
                used = set(''.join(g.rows())) - {'.'}
                assert used <= set(m['pal']), (m['id'], pose, used - set(m['pal']))
                f.write(f"pose {pose}\n")
                f.write('\n'.join(g.rows()) + '\n')
    icons = [icon_beacon(), icon_lantern(), icon_lampwing()]
    with open(os.path.join(HERE, 'icons.txt'), 'w', encoding='utf-8') as f:
        f.write('# Round 2 launcher icons: 36x36 cells, 3 units each on the 108-unit adaptive canvas.\n'
                '# Safe zone (66 units) = cells 7..28. Layers: bg, fg, mono ("M" = the one colour).\n')
        for ic in icons:
            f.write(f"\n@icon {ic['id']} | {ic['name']}\n")
            for k, v in ic['pal'].items():
                f.write(f"{k}={v}\n")
            for layer in ('bg', 'fg', 'mono'):
                g = ic[layer]
                used = set(''.join(g.rows())) - {'.'}
                assert layer == 'mono' or used <= set(ic['pal']), (ic['id'], layer, used - set(ic['pal']))
                if layer in ('fg', 'mono'):
                    for y in range(36):
                        for x in range(36):
                            if g.g[y][x] != '.' and not (7 <= x <= 28 and 7 <= y <= 28):
                                print('WARN outside safe zone', ic['id'], layer, x, y)
                f.write(f"layer {layer}\n")
                f.write('\n'.join(g.rows()) + '\n')


if __name__ == '__main__':
    write()

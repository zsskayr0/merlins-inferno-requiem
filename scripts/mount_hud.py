"""Generates the mount HUD textures (textures/gui/mount_hud). One texel = one GUI pixel; no text baked in.

    python scripts/mount_hud.py [preview_dir]

Layout (HUD space, 160 x 52): emblem ring centred on (23.5, 25.5), name plate y 2..15, bars at (44, 18) and (44, 31).
MountHud.java mirrors these offsets.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/merlins_inferno/textures/gui/mount_hud"

# ---- palette -------------------------------------------------------------------------------------------------------
OUTLINE = (8, 6, 6)
IRON_D = (30, 26, 27)
IRON = (52, 46, 48)
IRON_L = (80, 72, 74)
IRON_H = (118, 108, 106)
SILVER = (168, 158, 148)
SILVER_H = (206, 198, 186)
PANEL = (22, 17, 18)
PANEL_D = (16, 12, 13)
PANEL_L = (28, 22, 23)
TRACK = (12, 9, 9)
TRACK_D = (6, 4, 4)

RED = [(232, 92, 78), (204, 44, 46), (176, 30, 36), (168, 28, 34), (150, 24, 30), (122, 18, 24), (94, 13, 18), (66, 9, 13)]
RED_SPEC = (246, 150, 124)
AMBER = [(252, 226, 140), (244, 194, 66), (226, 158, 36), (220, 150, 34), (204, 132, 30), (176, 104, 24), (138, 76, 18), (96, 52, 12)]
AMBER_SPEC = (255, 244, 196)
TRAIL = [(250, 214, 196), (236, 186, 168), (220, 162, 146), (214, 154, 138), (200, 138, 124), (178, 116, 104), (150, 92, 84), (118, 70, 64)]
SPENT = [(150, 124, 92), (128, 102, 72), (112, 88, 60), (108, 84, 58), (98, 76, 52), (84, 64, 44), (68, 50, 34), (50, 36, 24)]

GEM = [(255, 136, 112), (226, 52, 50), (176, 22, 30), (118, 10, 18), (70, 6, 12)]

rng = random.Random(1337)


def img(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def put(im, x, y, c, a=255):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), (*c[:3], a))


def get_a(im, x, y):
    if 0 <= x < im.width and 0 <= y < im.height:
        return im.getpixel((x, y))[3]
    return 0


def jitter(c, amount):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, v + d)) for v in c)


# ---- bar track (12 tall hex capsule) ---------------------------------------------------------------------------------
BAR_W, BAR_H = 108, 12
SOCKET_END = 13           # divider columns 13..14
FILL_X0 = 15              # first fill column inside the track
FILL_Y0 = 2               # fill rows 2..9


def hex_inside(x, y, w, h=BAR_H, pad=0):
    half = h // 2
    inset = (half - 1 - y) if y < half else (y - half)
    inset = max(0, inset) + pad
    return y >= pad and y <= h - 1 - pad and inset <= x <= w - 1 - inset


def fill_mask(x, y):
    """Fill area in track coordinates."""
    return x >= FILL_X0 and hex_inside(x, y, BAR_W, pad=2)


def bar_track():
    im = img(BAR_W, BAR_H)
    for y in range(BAR_H):
        for x in range(BAR_W):
            if not hex_inside(x, y, BAR_W):
                continue
            if not hex_inside(x, y, BAR_W, pad=1):
                put(im, x, y, OUTLINE)
            elif not hex_inside(x, y, BAR_W, pad=2):
                # bevelled iron rim: lit from the top-left
                upper = y < BAR_H // 2
                c = IRON_L if upper else IRON_D
                if y == 1 and 6 < x < BAR_W - 7:
                    c = IRON_H if (x // 2) % 9 else SILVER
                put(im, x, y, c)
            elif x < SOCKET_END:
                put(im, x, y, jitter(PANEL_D, 2))
            elif x < FILL_X0:
                put(im, x, y, IRON_L if x == SOCKET_END else OUTLINE)
            else:
                c = TRACK_D if y == 2 else TRACK
                put(im, x, y, jitter(c, 2) if y > 2 else c)
    # the divider gets a silver rivet
    put(im, SOCKET_END, 5, SILVER)
    put(im, SOCKET_END, 6, IRON_H)
    return im


def bar_fill(ramp, spec, streaks=True):
    im = img(BAR_W - FILL_X0, BAR_H - 4)
    for y in range(2, BAR_H - 2):
        for x in range(FILL_X0, BAR_W):
            if not fill_mask(x, y):
                continue
            c = ramp[y - 2]
            if y in (4, 5, 6) and (x * 7 + y * 3) % 23 == 0:
                c = ramp[min(7, y - 1)]        # brushed clusters, not noise
            put(im, x - FILL_X0, y - 2, c)
    if streaks:
        # short glints along the upper surface
        for gx in range(4, im.width - 6, 17):
            put(im, gx, 1, spec)
            put(im, gx + 1, 1, spec)
            put(im, gx + 2, 1, ramp[0])
            put(im, gx + 8, 0, spec)
    return im


def bar_shine():
    """Overlay brightened on top of a fill while critical; alpha shaped like the fill."""
    im = img(BAR_W - FILL_X0, BAR_H - 4)
    for y in range(2, BAR_H - 2):
        for x in range(FILL_X0, BAR_W):
            if fill_mask(x, y):
                a = 200 if y < 5 else 120 if y < 8 else 60
                put(im, x - FILL_X0, y - 2, (255, 236, 220), a)
    return im


# ---- icons -----------------------------------------------------------------------------------------------------------
HEART = [
    ".KK.KK..",
    "KhrKrrK.",
    "KhrrrrK.",
    "KrrrrdK.",
    ".KrrdK..",
    "..KdK...",
    "...K....",
]
BOLT = [
    "....KKKK",
    "...KhhaK",
    "..KhaaK.",
    ".KhaaKKK",
    "KhhhhhaK",
    "KKKKhaK.",
    "...KhK..",
    "..KaK...",
    "..KK....",
]


def icon(rows, palette):
    w = max(len(r) for r in rows)
    im = img(w, len(rows))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                put(im, x, y, palette[ch])
    return im


def heart():
    return icon(HEART, {"K": OUTLINE, "h": (246, 140, 120), "r": (204, 40, 44), "d": (122, 16, 22)})


def bolt(dim=False):
    if dim:
        return icon(BOLT, {"K": OUTLINE, "h": (150, 132, 108), "a": (96, 80, 60)})
    return icon(BOLT, {"K": OUTLINE, "h": (255, 236, 160), "a": (232, 160, 34)})


# ---- emblem ----------------------------------------------------------------------------------------------------------
EM_W, EM_H = 48, 52
CX, CY = 23.5, 25.5
R_OUT, R_IN = 20.0, 15.0


def spike(im, tip, base_a, base_b, light):
    """Iron spike, filled triangle with a lit edge."""
    xs = [tip[0], base_a[0], base_b[0]]
    ys = [tip[1], base_a[1], base_b[1]]
    for y in range(int(min(ys)) - 1, int(max(ys)) + 2):
        for x in range(int(min(xs)) - 1, int(max(xs)) + 2):
            px, py = x + .5, y + .5
            if inside_tri((px, py), tip, base_a, base_b):
                put(im, x, y, light if (x - tip[0]) * (base_b[1] - base_a[1]) < 0 else IRON)


def inside_tri(p, a, b, c):
    def s(p1, p2, p3):
        return (p1[0] - p3[0]) * (p2[1] - p3[1]) - (p2[0] - p3[0]) * (p1[1] - p3[1])
    d1, d2, d3 = s(p, a, b), s(p, b, c), s(p, c, a)
    neg = d1 < 0 or d2 < 0 or d3 < 0
    pos = d1 > 0 or d2 > 0 or d3 > 0
    return not (neg and pos)


def outline_pass(im, color=OUTLINE):
    src = im.copy()
    for y in range(im.height):
        for x in range(im.width):
            if src.getpixel((x, y))[3]:
                continue
            if any(get_a(src, x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                put(im, x, y, color)


def emblem_frame():
    im = img(EM_W, EM_H)
    # spikes first, the ring covers their bases
    def radial(angle_deg, length, half_width):
        a = math.radians(angle_deg)
        dx, dy = math.cos(a), math.sin(a)
        nx, ny = -dy, dx
        tip = (CX + dx * (R_OUT + length), CY + dy * (R_OUT + length))
        ba = (CX + dx * (R_OUT - 2) + nx * half_width, CY + dy * (R_OUT - 2) + ny * half_width)
        bb = (CX + dx * (R_OUT - 2) - nx * half_width, CY + dy * (R_OUT - 2) - ny * half_width)
        spike(im, tip, ba, bb, IRON_H)
    radial(-90, 7.5, 5.0)     # crown
    radial(180, 6.5, 4.5)     # back
    radial(-135, 4.5, 3.5)
    radial(-45, 4.5, 3.5)
    radial(135, 4.5, 3.5)
    radial(45, 4.5, 3.5)
    outline_pass(im)
    # ring
    for y in range(EM_H):
        for x in range(EM_W):
            d = math.hypot(x + .5 - CX, y + .5 - CY)
            if d > R_OUT + .5 or d < R_IN - .5:
                continue
            ang = math.atan2(y + .5 - CY, x + .5 - CX)
            light = -math.cos(ang + math.pi / 4)        # +1 toward the top-left
            if d > R_OUT - .5:
                c = OUTLINE
            elif d < R_IN + .5:
                c = (70, 12, 16) if light < .2 else (120, 24, 28)   # thin crimson inner lip
            elif d < R_IN + 1.5:
                c = OUTLINE
            elif d < R_IN + 2.5 and light > .5:
                c = SILVER
            elif d > R_OUT - 1.5:
                c = SILVER if light > .55 else IRON_H if light > 0 else IRON_D
            else:
                band = IRON_L if light > .3 else IRON if light > -.4 else IRON_D
                c = jitter(band, 3)
            put(im, x, y, c)
    # rivets on the band
    for deg in (-90, 0, 90, 180, -30, -150, 30, 150):
        a = math.radians(deg)
        rx = int(CX + math.cos(a) * (R_OUT - 2.5))
        ry = int(CY + math.sin(a) * (R_OUT - 2.5))
        put(im, rx, ry, SILVER_H if deg in (-90, 180, -150) else SILVER)
        put(im, rx + 1, ry + 1, OUTLINE)
    return im


def emblem_bg(core, mid, rim):
    im = img(30, 30)
    for y in range(30):
        for x in range(30):
            d = math.hypot(x + .5 - 15, y + .5 - 15)
            if d > 15:
                continue
            # light comes from the upper left; rim darkens
            t = d / 15 + (x + y - 29) / 70
            c = core if t < .45 else mid if t < .8 else rim
            # sparse weave so the disc reads as cloth / lacquer, not flat plastic
            if ((x * 3 + y * 5) % 11 == 0) and t < .9:
                c = tuple(max(0, v - 10) for v in c)
            put(im, x, y, c)
    return im


# Hyde head, facing right: long swept-back ears, heavy bear-like muzzle with a square nose, snarl, thick ruff.
# Built from spans so the anatomy can be tuned per row.  # fill  d fur crease  E eye  W tooth  M mouth  N nose
HYDE_SPANS = {
    3: [(3, 4)], 4: [(4, 7)], 5: [(5, 10)], 6: [(1, 2), (7, 13)], 7: [(2, 5), (9, 16)], 8: [(4, 8), (11, 19)],
    9: [(6, 21)], 10: [(7, 23)], 11: [(7, 27)], 12: [(6, 29)], 13: [(6, 29)], 14: [(5, 28)], 15: [(4, 27)],
    16: [(4, 25)], 17: [(3, 25)], 18: [(3, 24)], 19: [(2, 21)], 20: [(2, 19)], 21: [(1, 18)], 22: [(2, 17)],
    23: [(2, 16)], 24: [(3, 15)], 25: [(4, 5), (7, 9), (11, 14)], 26: [(5, 5), (8, 8), (12, 12)],
}
HYDE_MARKS = {
    "S": [(1, 6), (2, 6), (2, 7), (3, 7), (4, 7), (5, 7), (4, 8), (5, 8), (6, 8), (7, 8)],
    "d": [(5, 4), (6, 5), (7, 5), (9, 6), (10, 6), (12, 7), (13, 7), (8, 8),
          (16, 10), (17, 10), (18, 10), (19, 10), (21, 11), (23, 11),
          (7, 15), (8, 16), (9, 17), (5, 19), (6, 20), (7, 21), (11, 20), (12, 21), (13, 22), (8, 23), (9, 24),
          (14, 17), (15, 18), (16, 19)],
    "E": [(17, 11), (18, 11)],
    "N": [(26, 11), (27, 11), (28, 12), (29, 12)],
    "M": [(x, 14) for x in range(20, 29)] + [(x, 15) for x in range(18, 27)] + [(x, 16) for x in range(18, 25)],
    "W": [(21, 14), (24, 14), (27, 14), (26, 15), (23, 16), (19, 17), (22, 17)],
}


def spans_to_rows(spans, marks, size=30):
    grid = [["."] * size for _ in range(size)]
    for y, parts in spans.items():
        for a, b in parts:
            for x in range(a, b + 1):
                grid[y][x] = "#"
    for ch, pts in marks.items():
        for x, y in pts:
            grid[y][x] = ch
    return ["".join(r) for r in grid]


HYDE = spans_to_rows(HYDE_SPANS, HYDE_MARKS)
IVORY_H = (240, 232, 216)
IVORY = (214, 202, 182)
IVORY_S = (170, 156, 134)
IVORY_D = (112, 100, 86)


def species_head(rows, eye=(255, 62, 46)):
    im = img(30, 30)
    mask = [[ch != "." for ch in row] for row in rows]

    def filled(x, y):
        return 0 <= y < len(rows) and 0 <= x < len(rows[y]) and mask[y][x]

    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "E":
                put(im, x, y, eye)
            elif ch == "W":
                put(im, x, y, (248, 242, 226))
            elif ch == "M":
                put(im, x, y, (44, 6, 9))
            elif ch == "N":
                put(im, x, y, (28, 20, 20))
            elif ch == "d":
                put(im, x, y, IVORY_D)
            elif ch == "S":
                put(im, x, y, IVORY_S if filled(x, y - 1) else IVORY)
            else:
                lit = not filled(x, y - 1) or not filled(x - 1, y)
                dark = not filled(x, y + 1) or not filled(x + 1, y)
                if lit and not dark:
                    c = IVORY_H
                elif dark and not lit:
                    c = IVORY_S
                else:
                    c = IVORY
                # the throat and lower ruff fall into shadow
                if y > 18 and c == IVORY:
                    c = IVORY_S

                put(im, x, y, c)
    outline_pass(im, (26, 5, 7))
    # the disc clips the silhouette
    for y in range(30):
        for x in range(30):
            if math.hypot(x + .5 - 15, y + .5 - 15) > 14.6:
                put(im, x, y, (0, 0, 0), 0)
    return im


# ---- main frame ------------------------------------------------------------------------------------------------------
FR_W, FR_H = 160, 52


def erode(mask, w, h):
    out = set()
    for (x, y) in mask:
        if all((x + dx, y + dy) in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            out.add((x, y))
    return out


PLATE_X0, PLATE_X1 = 30, 122


def frame():
    im = img(FR_W, FR_H)
    shape = set()
    # bar panel: x 34..150, y 16..45, chevron right end reaching x 158
    px0, px1, py0, py1 = 34, 150, 16, 45
    mid = (py0 + py1) / 2
    for y in range(py0, py1 + 1):
        reach = px1 + max(0.0, 8.5 - abs(y - mid))
        for x in range(px0, FR_W):
            if x <= reach:
                shape.add((x, y))
    # name plate tab: slanted right edge
    for y in range(3, 17):
        for x in range(PLATE_X0, PLATE_X1 + (y - 3) // 2 + 1):
            shape.add((x, y))
    ring1 = shape - erode(shape, FR_W, FR_H)
    inner = erode(shape, FR_W, FR_H)
    ring2 = inner - erode(inner, FR_W, FR_H)
    for (x, y) in shape:
        if (x, y) in ring1:
            up = (x, y - 1) not in shape
            left = (x - 1, y) not in shape
            if up:
                c = SILVER if (x % 17) in (5, 6) else IRON_H
            elif left:
                c = IRON_L
            elif (x, y + 1) not in shape:
                c = IRON_D
            else:
                c = IRON
        elif (x, y) in ring2:
            c = OUTLINE if (x, y - 1) not in inner or (x - 1, y) not in inner else (18, 13, 14)
        else:
            c = PANEL_D if y < 16 else PANEL
            r = rng.random()
            if r < .06:
                c = (14, 10, 11)
            elif r < .09:
                c = PANEL_L
        put(im, x, y, c)
    outline_pass(im)
    # seam between plate and panel: the plate sits on the panel's top rim
    for x in range(PLATE_X0 + 2, PLATE_X1 + 6):
        if (x, 15) in inner and (x, 16) in inner:
            put(im, x, 15, OUTLINE)
            put(im, x, 16, IRON_L if (x % 17) not in (5, 6) else SILVER)
            put(im, x, 17, (18, 13, 14))
    # rivets
    for rx, ry in ((147, 20), (147, 41), (118, 6)):
        put(im, rx, ry, SILVER)
        put(im, rx + 1, ry + 1, OUTLINE)
    return im


GEM_ROWS = [
    "...K...",
    "..KsK..",
    ".KshgK.",
    "KshggdK",
    ".KggdK.",
    "..KdK..",
    "...K...",
]


def gem(lit=False):
    pal = {"K": OUTLINE, "s": SILVER, "h": GEM[0], "g": GEM[1], "d": GEM[3]}
    if lit:
        pal = {"K": (60, 8, 10), "s": (255, 210, 190), "h": (255, 200, 170), "g": (255, 90, 70), "d": (200, 30, 36)}
    return icon(GEM_ROWS, pal)


def gem_setting():
    """Iron mount the gem sits in: small horizontal wings."""
    rows = [
        "....KKKKK....",
        "KK.KIIIIIK.KK",
        "KIKIIDDDIIKIK",
        ".KIIDDDDDIIK.",
        "..KIIDDDIIK..",
        "...KKIIIKK...",
        ".....KKK.....",
    ]
    return icon(rows, {"K": OUTLINE, "I": IRON_L, "D": IRON_D})


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "emblem").mkdir(exist_ok=True)
    files = {
        "frame.png": frame(),
        "emblem_frame.png": emblem_frame(),
        "emblem_bg_crimson.png": emblem_bg((110, 20, 26), (82, 14, 20), (50, 8, 12)),
        "emblem_bg_azure.png": emblem_bg((32, 64, 104), (22, 46, 80), (12, 26, 50)),
        "emblem/hyde.png": species_head(HYDE),
        "bar_track.png": bar_track(),
        "bar_health.png": bar_fill(RED, RED_SPEC),
        "bar_stamina.png": bar_fill(AMBER, AMBER_SPEC),
        "bar_trail.png": bar_fill(TRAIL, TRAIL[0], streaks=False),
        "bar_spent.png": bar_fill(SPENT, SPENT[0], streaks=False),
        "bar_shine.png": bar_shine(),
        "icon_heart.png": heart(),
        "icon_bolt.png": bolt(),
        "icon_bolt_spent.png": bolt(dim=True),
        "ornament_gem.png": gem(),
        "ornament_gem_lit.png": gem(lit=True),
        "ornament_setting.png": gem_setting(),
    }
    for name, im in files.items():
        im.save(OUT / name)
    if len(sys.argv) > 1:
        preview(Path(sys.argv[1]), files)


def compose(files, health=96, max_health=120, stamina=54, max_stamina=78, bg="emblem_bg_crimson.png"):
    hud = img(FR_W, FR_H)
    hud.alpha_composite(files["frame.png"])
    for bx, by, value, maximum, fill, ic in ((44, 18, health, max_health, "bar_health.png", "icon_heart.png"),
                                             (44, 31, stamina, max_stamina, "bar_stamina.png", "icon_bolt.png")):
        hud.alpha_composite(files["bar_track.png"], (bx, by))
        f = files[fill]
        w = round(f.width * value / maximum)
        if w:
            hud.alpha_composite(f.crop((0, 0, w, f.height)), (bx + FILL_X0, by + 2))
        i = files[ic]
        hud.alpha_composite(i, (bx + 2 + (11 - i.width) // 2, by + (BAR_H - i.height) // 2))
    hud.alpha_composite(files["ornament_setting.png"], (93, 43))
    hud.alpha_composite(files["ornament_gem.png"], (96, 43))
    hud.alpha_composite(files[bg], (9, 11))
    hud.alpha_composite(files["emblem/hyde.png"], (9, 11))
    hud.alpha_composite(files["emblem_frame.png"], (0, 0))
    return hud


def preview(directory, files):
    directory.mkdir(parents=True, exist_ok=True)
    hud = compose(files)
    hud.resize((hud.width * 8, hud.height * 8), Image.NEAREST).save(directory / "hud_x8.png")
    sheet = Image.new("RGBA", (FR_W * 3 + 40, FR_H * 3 + 20), (40, 52, 36, 255))
    for i, (h, s) in enumerate(((120, 78), (72, 46), (18, 12))):
        sheet.alpha_composite(compose(files, h, 120, s, 78), (10 + i * (FR_W + 10), 10))
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(directory / "states_x3.png")
    files["emblem/hyde.png"].resize((240, 240), Image.NEAREST).save(directory / "hyde_x8.png")


if __name__ == "__main__":
    main()

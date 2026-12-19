"""Builds the creature profile's and the Grimmorium's paper textures from a local copy of Humble Pixel's "Paper UI System" pack.

    python scripts/import_paper_ui.py "<...>/Humble Gift - Paper UI System v1.1"

The pack's licence allows using and modifying the art in a project but not redistributing it, so neither the pack nor
what this writes belongs in the (public) repository: the output folder is git-ignored and every checkout that wants the
paper look runs this once. Without it the screens fall back to plain parchment fills (see Paper.java and PaperPiece.java).

Only cutting, joining and turning: no pixel is repainted. The bookmarks are the mod's own art and are not made here.
Nothing green is taken: the pack's accent is green, the mod's is the rubricator's red, so pieces striped in green are left out.
"""
import glob
import sys
from collections import Counter
from pathlib import Path

from PIL import Image, ImageDraw

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/merlins_inferno/textures/gui"
OUT = TEXTURES / "creature_profile/paper"
GRIMMORIUM = TEXTURES / "grimmorium/paper"
PAPER, BACK, LINE = (236, 221, 192), (206, 185, 144), (180, 167, 148)
CLEAR = (0, 0, 0, 0)


def keep(im, columns, rows):
    """The given column and row ranges, closed up: a nine-slice with the slack taken out instead of stretched."""
    w, h = sum(b - a for a, b in columns), sum(b - a for a, b in rows)
    out, x = Image.new("RGBA", (w, h)), 0
    for a, b in columns:
        y = 0
        for c, d in rows:
            out.paste(im.crop((a, c, b, d)), (x, y))
            y += d - c
        x += b - a
    return out


def front_sheet(shop):
    """The upper sheet alone, cut out of the stacked pair."""
    px = shop.load()
    xs = [x for x in range(shop.width) for y in range(120, 300) if px[x, y][:3] == PAPER]
    ys = [y for y in range(shop.height) for x in range(120, 300) if px[x, y][:3] == PAPER]
    sheet = shop.crop((min(xs), min(ys), max(xs) + 1, max(ys) + 1))
    px = sheet.load()
    for x in range(sheet.width):
        for y in range(sheet.height):
            if px[x, y][:3] in (BACK, (149, 137, 121)):
                px[x, y] = CLEAR
    return sheet


def back_sheet(front, degrees):
    """The lower sheet is the same one in the pack's darker paper, turned a little, as the pack stacks them."""
    sheet = front.copy()
    px = sheet.load()
    for x in range(sheet.width):
        for y in range(sheet.height):
            if px[x, y][3]:
                px[x, y] = {PAPER: BACK + (255,), LINE: (149, 137, 121, 255)}.get(px[x, y][:3], BACK + (255,))
    return sheet.rotate(degrees, Image.NEAREST, expand=True)


def main(pack):
    root = Path(pack) / "Sprites"
    OUT.mkdir(parents=True, exist_ok=True)

    def number(path):
        return int("".join(c for c in Path(path).stem if c.isdigit()) or 0)

    def folder(sub):
        return sorted(glob.glob(glob.escape(str(root / sub)) + "/*.png"), key=number)

    front = front_sheet(Image.open(folder("Paper UI Pack/Folding & Cutout/8 Shop")[0]).convert("RGBA"))
    w, h = front.size
    print("sheet", w, h)

    # The dog-ear is lifted off and put back after trimming, which would otherwise cut through it.
    ear = Image.new("L", front.size)
    ImageDraw.Draw(ear).polygon([(w - 102, 0), (w - 18, 36), (w, 12), (w, 0)], fill=255)
    corner = front.copy()
    # Its ruled lines and flourish would no longer meet the trimmed sheet's: paper where it lies flat, its shade in the fold.
    px, seen = corner.load(), ear.load()
    shade = Counter(px[x, y] for x in range(w - 102, w) for y in range(45) if seen[x, y] and px[x, y][3]
                    and px[x, y][:3] not in (PAPER, LINE)).most_common(1)[0][0]
    old = corner.copy().load()

    def inside(x, y):
        return 0 <= x < w and 0 <= y < h

    for y in range(1, 60):
        for x in range(w - 109, w - 1):
            if seen[x, y] and (px[x, y][:3] == LINE or not px[x, y][3] and any(px[i, y][3] for i in range(x + 1, w))):
                folded = any(all(any(inside(x + i * k * s, y + j * k * s) and old[x + i * k * s, y + j * k * s] == shade for k in range(1, 6))
                                 for s in (-1, 1)) for i, j in ((1, 0), (0, 1), (1, 1), (1, -1)))
                px[x, y] = shade if folded else PAPER + (255,)
    front.paste(front.crop((0, 0, 110, 60)).transpose(Image.FLIP_LEFT_RIGHT), (w - 110, 0))

    def sized(width, height, top, flip, cut):
        # The margin outside the ruled line loses some pixels, more at the sides of the narrower sheet; the fold and the corner flourishes stay whole.
        left = 70
        right = width - (left - cut)
        columns = [(0, 4), (4 + cut, left), (w - right - cut, w - 4 - cut), (w - 4, w)]
        bottom = height - (top - 7)
        rows = [(0, 4), (11, top), (h - bottom - 7, h - 11), (h - 4, h)]
        sheet = keep(front, columns, rows)
        assert sheet.size == (width, height), sheet.size
        if flip:
            box = (w - 110, 0, w, 45)
            sheet.paste(corner.crop(box), (width - 110, 0), ear.crop(box))
            sheet = sheet.transpose(Image.FLIP_LEFT_RIGHT)
        return sheet

    for name, width, height, top, flip, cut, turn in (("left", 164, 320, 150, False, 7, 3.2), ("right", 178, 217, 110, True, 10, -3.6)):
        sheet = sized(width, height, top, flip, cut)
        sheet.save(OUT / f"{name}_front.png")
        back = back_sheet(sheet, turn)
        back.save(OUT / f"{name}_back.png")
        print(name, sheet.size, back.size)

    # The Grimmorium is one wide sheet, cut the same way: the margins close up, the ruled frame and flourishes stay whole.
    GRIMMORIUM.mkdir(parents=True, exist_ok=True)
    sheet = sized(296, 320, 150, False, 7)
    sheet.save(GRIMMORIUM / "sheet.png")
    back = back_sheet(sheet, 2.2)
    back.save(GRIMMORIUM / "sheet_back.png")
    print("grimmorium sheet", sheet.size, back.size)

    # A low banner of the same paper, for titles laid over the game: the Circle's opening, the oath's name.
    banner = sized(300, 78, 39, False, 7)
    # The cut leaves its right end straight, where the bestiary's sheet met the spine; the torn left end is mirrored over it.
    half = banner.width // 2
    banner.paste(banner.crop((0, 0, half, banner.height)).transpose(Image.FLIP_LEFT_RIGHT), (banner.width - half, 0))
    banner.save(GRIMMORIUM / "banner.png")
    back = back_sheet(banner, 1.2)
    back.save(GRIMMORIUM / "banner_back.png")
    print("grimmorium banner", banner.size, back.size)


def strip(frames):
    """Frames of one size stacked top to bottom, as PaperPiece reads them."""
    w, h = frames[0].size
    out = Image.new("RGBA", (w, h * len(frames)))
    for i, frame in enumerate(frames):
        assert frame.size == (w, h), frame.size
        out.paste(frame, (0, i * h))
    return out


def green(im):
    """Pixels of the pack's green accent, which must never reach the mod."""
    pixels = im.get_flattened_data() if hasattr(im, "get_flattened_data") else im.getdata()
    return sum(1 for r, g, b, a in pixels if a and g > r + 40 and g > b + 10)


def grimmorium(root):
    """The Grimmorium's pieces (see PaperPiece.java): stamp, highlighter corners and the appearing cover."""
    GRIMMORIUM.mkdir(parents=True, exist_ok=True)

    def frames(sub):
        files = sorted(glob.glob(glob.escape(str(root / sub)) + "/*.png"), key=lambda p: int(Path(p).stem))
        return [Image.open(p).convert("RGBA") for p in files]

    pieces = {
        # At rest, then the twenty frames of the stroke.
        "stamp": strip(frames("Content/9 Stamp/Stamp/idle") + frames("Content/9 Stamp/Stamp/Stamped")),
        # The four single red corners; the others are a full frame, a cross and hearts.
        "highlight": strip(frames("Content/6 Highlighter")[:4]),
        # The flat header's cover, burning away; it is paper-coloured only, so it lies over any writing.
        "appear": strip(frames("Content Appear Animation/Plain/1 Headers/4")),
    }
    for name, im in pieces.items():
        assert not green(im), name
        im.save(GRIMMORIUM / f"{name}.png")
        print(name, im.size)


if __name__ == "__main__":
    main(sys.argv[1])
    grimmorium(Path(sys.argv[1]) / "Sprites")

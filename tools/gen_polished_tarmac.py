"""Draws the top faces of Polished Tarmac: the road with its inlaid border lines.

One 16 px tile for each of the 256 ways a block can be surrounded, in a 16x16 sheet; the tile index is the key
client/PolishedTarmacModel builds: bit set = the road goes on towards N, E, S, W, NW, NE, SW, SE (bits 0 to 7).
Pure Python, no Pillow. Run from anywhere: python tools/gen_polished_tarmac.py
"""
import math
import struct
import zlib
from pathlib import Path

TEXTURES = Path(__file__).resolve().parents[1] / "src/main/resources/assets/merlins_inferno/textures/block/cement"

C = 2.0      # inset of a line's centre from the edge of the block, in pixels
HALF = 1.0   # half width of the pale stone; one more pixel around it is the dark groove it sits in
AROUND = ((0, -1), (1, 0), (0, 1), (-1, 0), (-1, -1), (1, -1), (-1, 1), (1, 1))  # N E S W NW NE SW SE
OPPOSITE = {"n": "s", "s": "n", "e": "w", "w": "e"}


def read_png(path):
    data = path.read_bytes()
    pos, idat, palette = 8, b"", None
    while pos < len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            width, height, depth, colour = struct.unpack(">IIBB", body[:10])
        elif kind == b"PLTE":
            palette = body
        elif kind == b"IDAT":
            idat += body
    raw = zlib.decompress(idat)
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[colour]
    stride = (width * channels * depth + 7) // 8
    step = max(1, channels * depth // 8)
    rows, previous, i = [], bytearray(stride), 0
    for _ in range(height):
        kind, line = raw[i], bytearray(raw[i + 1:i + 1 + stride])
        i += 1 + stride
        for x in range(stride):
            a = line[x - step] if x >= step else 0
            b = previous[x]
            c = previous[x - step] if x >= step else 0
            if kind == 1:
                line[x] = (line[x] + a) & 255
            elif kind == 2:
                line[x] = (line[x] + b) & 255
            elif kind == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif kind == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        previous = line
        if depth < 8:
            values = [(line[k * depth // 8] >> (8 - depth - k * depth % 8)) & ((1 << depth) - 1) for k in range(width)]
        else:
            values = line[::depth // 8]
        pixels = []
        for x in range(width):
            if colour == 3:
                pixels.append(tuple(palette[values[x] * 3:values[x] * 3 + 3]))
            elif colour in (0, 4):
                grey = values[x * channels] * (255 // ((1 << min(depth, 8)) - 1))
                pixels.append((grey, grey, grey))
            else:
                pixels.append(tuple(values[x * channels:x * channels + 3]))
        rows.append(pixels)
    return rows


def write_png(path, image):
    height, width = len(image), len(image[0])
    raw = b"".join(b"\0" + bytes(v for pixel in row for v in pixel) for row in image)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def segments(key):
    """The line pieces of one block, in its own 0..16 space."""
    road = {offset: bool(key >> bit & 1) for bit, offset in enumerate(AROUND)}
    out = {side: not road[offset] for side, offset in zip("nesw", AROUND[:4])}
    segs, used = [], set()
    # 45 degree step: two adjacent sides lined, the other two open, and the staircase goes on at one end
    for a, b, flank_a, flank_b, seg in (("n", "e", (-1, -1), (1, 1), ((0, C), (16 - C, 16))),
                                        ("n", "w", (1, -1), (-1, 1), ((16, C), (C, 16))),
                                        ("s", "e", (-1, 1), (1, -1), ((0, 16 - C), (16 - C, 0))),
                                        ("s", "w", (1, 1), (-1, -1), ((16, 16 - C), (C, 0)))):
        if (out[a] and out[b] and not out[OPPOSITE[a]] and not out[OPPOSITE[b]] and not {a, b} & used
                and (road[flank_a] or road[flank_b])):
            segs.append(seg)
            used |= {a, b}

    def low(side):
        return C if out[side] else 0

    def high(side):
        return 16 - C if out[side] else 16

    if out["n"] and "n" not in used:
        segs.append(((low("w"), C), (high("e"), C)))
    if out["s"] and "s" not in used:
        segs.append(((low("w"), 16 - C), (high("e"), 16 - C)))
    if out["w"] and "w" not in used:
        segs.append(((C, low("n")), (C, high("s"))))
    if out["e"] and "e" not in used:
        segs.append(((16 - C, low("n")), (16 - C, high("s"))))
    # inner corner: the road goes on both ways but not diagonally between them
    for a, b, diagonal, seg in (("n", "e", (1, -1), ((16 - C, 0), (16, C))), ("n", "w", (-1, -1), ((C, 0), (0, C))),
                                ("s", "e", (1, 1), ((16 - C, 16), (16, 16 - C))),
                                ("s", "w", (-1, 1), ((C, 16), (0, 16 - C)))):
        if not out[a] and not out[b] and not road[diagonal]:
            segs.append(seg)
    return segs


def distance(px, py, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    t = 0 if not dx and not dy else max(0, min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - a[0] - t * dx, py - a[1] - t * dy)


def tile(key, tarmac, stone):
    pieces = segments(key)
    image = [list(row) for row in tarmac]
    for y in range(16):
        for x in range(16):
            d = min((distance(x + .5, y + .5, a, b) for a, b in pieces), default=99)
            if d <= HALF + .01:
                pixel = stone[y * len(stone) // 16][x * len(stone) // 16]
                wear = ((x * 7 + y * 13 + x * y) % 5) * 7 - 14
                image[y][x] = tuple(max(0, min(255, pixel[i] * (80, 76, 66)[i] // 100 + wear)) for i in range(3))
            elif d <= HALF + 1:
                image[y][x] = tuple(v * 55 // 100 for v in image[y][x])
    return image


def main():
    tarmac = read_png(TEXTURES / "tarmac.png")
    stone = read_png(TEXTURES / "white_cement.png")
    tiles = [tile(key, tarmac, stone) for key in range(256)]
    sheet = [[pixel for column in range(16) for pixel in tiles[row * 16 + column][y]]
             for row in range(16) for y in range(16)]
    write_png(TEXTURES / "polished_tarmac_connected.png", sheet)
    write_png(TEXTURES / "polished_tarmac.png", tiles[0])  # a lone block, framed: the item and the particles


if __name__ == "__main__":
    main()

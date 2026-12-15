"""Build the original Hyde saddle's GeckoLib model, Blockbench source and two textures."""

import base64
from io import BytesIO
import json
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/merlins_inferno"
SOURCE = ROOT / "docs/hyde/model/12_saddle"
DEST = ASSETS / "textures/entity/hyde/equipment"
SIDES = ("west", "east", "north", "south", "up", "down")
ATLAS_SIZE = (128, 128)

# From deepest seam to abrasion. Leather, bound felt and forged iron have their own values.
PALETTE = {
    "welt": ("#221613", "#32221d", "#433028", "#543a2e", "#694837", "#805944"),
    "hide": ("#251913", "#382720", "#4c342a", "#604235", "#73503f", "#936a53"),
    "strap": ("#221712", "#33221c", "#442f26", "#574035", "#6d4d3d", "#8c6854"),
    "iron": ("#242527", "#393939", "#505052", "#656566", "#818181", "#a19d94"),
}
THREAD = ("#765a46", "#97765a")


def part(name, center, size, material, rotation=(0, 0, 0), profile="plain"):
    return {"name": name, "center": center, "size": size, "material": material,
            "rotation": rotation, "profile": profile}


def mirrored_parts(side):
    suffix = "L" if side < 0 else "R"
    def piece(name, center, size, material, rotation=(0, 0, 0), profile="plain"):
        x, y, z = center
        pitch, yaw, roll = rotation
        return part(f"{name}_{suffix}", (side*x, y, z), size, material,
                    (pitch, side*yaw, side*roll), profile)

    return [
        piece("Stitched girth saddle tab", (5.88, 22.40, 3.95), (1.28, 1.26, 2.19), "hide",
              (-6, -8, -32), "skirt"),
        piece("Stitched rear saddle tab", (5.58, 22.62, 6.41), (1.05, 1.08, 1.62), "hide",
              (8, 9, -32), "skirt"),
        piece("Girth shoulder billet", (6.32, 21.89, 4.26), (.39, 1.66, 1.05), "strap",
              (-9, -4, 11), "strap"),
        piece("Rear keeper strap", (6.02, 21.37, 6.63), (.39, 2.30, .79), "strap",
              (-11, -6, 10), "strap"),
        piece("Rear strap keeper", (6.22, 21.66, 6.61), (.24, .33, .98), "welt",
              (-10, -6, 10), "rail"),
        piece("Girth fixing rivet", (6.41, 22.23, 4.13), (.19, .30, .29), "iron"),
        piece("Girth buckle backing", (6.04, 20.84, 4.76), (.41, 1.75, 1.62), "strap",
              (-7, 0, 6), "strap"),
        piece("Girth free end", (5.97, 20.12, 4.73), (.28, .82, .86), "strap",
              (4, 0, -3), "strap"),
        piece("Iron buckle upper", (6.28, 21.47, 4.72), (.26, .24, 1.39), "iron"),
        piece("Iron buckle lower", (6.28, 20.32, 4.72), (.26, .24, 1.39), "iron"),
        piece("Iron buckle front", (6.28, 20.89, 4.14), (.26, 1.13, .23), "iron"),
        piece("Iron buckle rear", (6.28, 20.89, 5.30), (.26, 1.13, .23), "iron"),
        piece("Buckle tongue", (6.31, 20.77, 4.68), (.22, .54, .19), "iron", (16, 0, 0)),
    ]


PARTS = [*mirrored_parts(-1), *mirrored_parts(1)]

# z, half-width, crown height. The ends taper independently of the transverse leather profile.
PANELS = {
    "Dark leather saddle pad": {
        "sections": [(-2.75, 3.9, 23.64), (-1.5, 5.0, 23.65), (1.5, 5.78, 23.53),
                     (3.3, 6.44, 23.52), (5.9, 6.45, 23.39), (7.1, 5.96, 23.43), (8.76, 4.25, 23.48)],
        "profile": ((-1, -1.96), (-.947, -.70), (-.86, -.15), (-.69, .01), (0, .07),
                    (.69, .01), (.86, -.15), (.947, -.70), (1, -1.96)),
        "depth": .40, "top": (29, 70, 30, 26), "edge": (29, 100, 30, 9), "material": "pad",
    },
    "Lapped waxed leather seat": {
        "sections": [(-2.34, 3.36, 24.24), (-1.12, 4.51, 24.52), (1.72, 4.83, 24.26),
                     (3.92, 4.73, 24.28), (5.88, 4.78, 24.58), (8.07, 3.96, 24.62)],
        "profile": ((-1, -.32), (-.88, .04), (-.57, .09), (-.25, -.08), (0, -.14),
                    (.25, -.08), (.57, .09), (.88, .04), (1, -.32)),
        "depth": .54, "top": (0, 70, 26, 26), "edge": (0, 100, 26, 9), "material": "seat",
    },
    "Front rolled leather bow": {
        "sections": [(-2.99, 3.17, 24.67), (-2.34, 4.05, 25.12), (-1.54, 4.36, 25.17),
                     (-.76, 4.09, 24.86), (.03, 3.66, 24.52)],
        "profile": ((-1, -.40), (-.87, -.08), (-.64, .07), (-.34, -.065), (0, -.22),
                    (.34, -.065), (.64, .07), (.87, -.08), (1, -.40)),
        "depth": .60, "top": (63, 70, 24, 13), "edge": (63, 85, 24, 9), "material": "front",
    },
    "Deep leather cantle": {
        "sections": [(5.24, 4.29, 24.64), (6.19, 4.47, 25.19), (7.23, 4.44, 25.94),
                     (7.91, 4.18, 25.85), (8.74, 3.53, 25.19)],
        "profile": ((-1, -.69), (-.89, -.17), (-.63, .09), (-.34, -.08), (0, -.24),
                    (.34, -.08), (.63, .09), (.89, -.17), (1, -.69)),
        "depth": .74, "top": (91, 70, 26, 13), "edge": (91, 85, 26, 9), "material": "rear",
    },
}


def face_size(part, face):
    w, h, l = part["size"]
    horizontal, vertical = {"up": (w, l), "down": (w, l), "north": (w, h), "south": (w, h),
                            "west": (l, h), "east": (l, h)}[face]
    return max(1, round(horizontal*1.65)), max(1, round(vertical*1.65))


def paint_face(material, profile, face, size):
    w, h = size
    colors = PALETTE[material]
    top = face == "up"
    tile = Image.new("RGBA", size, colors[3 if top else 2])
    d = ImageDraw.Draw(tile)
    if material == "iron":
        d.line((0, 0, w-1, 0), fill=colors[4 if top else 3])
        d.point((0, 0), fill=colors[5 if top else 4])
        if h > 2:
            d.line((0, h-1, w-1, h-1), fill=colors[1])
        return tile
    if face == "down":
        d.rectangle((0, 0, w-1, h-1), fill=colors[1])
        return tile

    if h > 1:
        d.line((0, 0, w-1, 0), fill=colors[4 if top else 3])
        if h >= 3:
            d.line((0, h-1, w-1, h-1), fill=colors[1])

    if face in ("west", "east") and profile in ("skirt", "rail") and w >= 4:
        for x in range(1, w-1, 2):
            d.point((x, 0 if h < 3 else h-2), fill=THREAD[0] if profile != "skirt" else THREAD[1])
    if profile == "strap" and h >= 4:
        d.point((w//2, h-2), fill=colors[0])
    if profile == "skirt" and min(w, h) >= 3:
        d.line((1, 0, 2, 0), fill=colors[4])
        d.point((w-2, max(1, h-3)), fill=colors[3])
    return tile


def leather_panel(kind, size, edge=False):
    w, h = size
    colors = {
        "seat": ("#291d1a", "#382623", "#49322c", "#583e35", "#674b3f", "#765a49"),
        "pad": ("#211a1a", "#2c2222", "#362a29", "#413331", "#51413b", "#6b574d"),
        "front": ("#2b1c16", "#3c2921", "#52382d", "#624437", "#785643", "#886754"),
        "rear": ("#2b1c17", "#3f2a24", "#52392f", "#66473b", "#745244", "#8e6a55"),
    }[kind]
    image = Image.new("RGBA", size, colors[1 if edge else 2])
    d = ImageDraw.Draw(image)
    if edge:
        # The turned leather lip catches light in clusters above its darker underside.
        d.polygon([(0, 0), (w-1, 0), (w-1, 2), (w-5, 3), (8, 4), (5, 3), (0, 2)], colors[2])
        d.polygon([(1, 6), (w-3, 6), (w-1, 7), (w-1, h-1), (0, h-1)], colors[0])
        d.line((2, 0, 6, 1), colors[3])
        d.line((w-9, 1, w-5, 0), colors[3])
        for x in range(3, w-2, 3):
            d.point((x, 4 if 6 <= x < w-5 else 3), colors[5 if kind == "pad" else 4])
        return image

    if kind == "seat":
        # Broad, irregular patches show compressed padding and rubbed wax, with no repeating grain.
        d.polygon([(0, 5), (3, 2), (9, 1), (10, 3), (15, 3), (18, 2), (22, 3), (25, 7),
                   (25, 10), (22, 9), (19, 6), (15, 7), (9, 6), (6, 7), (3, 9), (0, 8)], colors[1])
        d.polygon([(2, 21), (5, 17), (7, 16), (10, 18), (16, 19), (19, 18), (22, 16), (25, 19),
                   (25, 25), (0, 25)], colors[1])
        d.polygon([(4, 12), (7, 9), (11, 8), (16, 8), (17, 9), (20, 10), (22, 12),
                   (20, 15), (17, 16), (12, 16), (8, 15), (6, 14), (4, 14)], colors[3])
        d.polygon([(7, 12), (9, 11), (14, 11), (15, 12), (13, 13), (10, 14), (8, 14)], colors[4])
        d.polygon([(14, 15), (17, 14), (19, 13), (20, 13), (18, 15), (17, 16)], colors[4])
        d.line((8, 19, 10, 20, 12, 20), colors[0])
        d.line((17, 20, 19, 19, 20, 19), colors[0])
        d.line((5, 8, 7, 7, 9, 7), colors[0])
        d.line((12, 12, 13, 12), colors[5])
        d.point([(4, 13), (10, 10), (18, 15), (20, 11)], colors[4])
        d.point([(8, 16), (10, 16), (13, 14), (18, 11), (14, 9)], colors[2])
        outer = [(1, 4), (1, 7), (2, 10), (1, 13), (2, 16), (2, 19), (3, 22)]
        d.point(outer, colors[5])
        d.point([(24-x, y+1) for x, y in outer], colors[5])
    elif kind == "pad":
        d.polygon([(0, 0), (11, 0), (8, 6), (7, 11), (6, 16), (8, 22), (10, 25), (0, 25)], colors[1])
        d.polygon([(29, 0), (20, 0), (22, 8), (23, 14), (22, 20), (19, 25), (29, 25)], colors[1])
        d.polygon([(2, 12), (6, 10), (7, 12), (6, 18), (4, 20), (1, 19)], colors[3])
        d.polygon([(29, 7), (24, 9), (22, 14), (24, 15), (25, 20), (29, 19)], colors[3])
        d.line((0, 11, 0, 16, 1, 19, 2, 21), colors[0])
        d.line((29, 10, 28, 15, 29, 20, 27, 22), colors[0])
        d.line((2, 11, 3, 12, 3, 15), colors[4])
        d.line((26, 16, 25, 18, 24, 19), colors[4])
        d.point([(1, y) for y in (3, 6, 9, 12, 15, 18)] + [(2, 21), (4, 23), (7, 24)], colors[5])
        d.point([(28, y) for y in (4, 7, 10, 13, 16)] + [(27, 19), (27, 21), (25, 23), (22, 24)], colors[5])
    else:
        # Separate welt shading on the roll, short wear patches on the crown and a puckered seam.
        d.polygon([(0, 0), (w-1, 0), (w-1, 2), (w-6, 2), (w-8, 3), (9, 2), (5, 3), (0, 2)], colors[1])
        d.polygon([(1, 10), (5, 8), (8, 9), (13, 9), (15, 8), (19, 8), (w-2, 10),
                   (w-1, 12), (0, 12)], colors[1])
        d.polygon([(3, 6), (6, 4), (10, 3), (15, 4), (18, 4), (w-3, 6),
                   (w-5, 7), (14, 6), (9, 6), (4, 7)], colors[3])
        marks = [(5, 5), (6, 5), (11, 4), (12, 4), (17, 5), (18, 6)]
        d.point(marks if kind == "front" else [(w-1-x, y+1) for x, y in marks], colors[4])
        for x, y in [(3, 9), (6, 9), (9, 10), (12, 10), (15, 9), (18, 9), (w-3, 8)]:
            d.point((x, y), colors[5])
    return image


def panel_faces(panel):
    sections, profile = panel["sections"], panel["profile"]
    top, edge = panel["top"], panel["edge"]
    profile_size = len(profile)
    ring = profile + ((.83, profile[-1][1]-.12), (-.83, profile[0][1]-.12))

    def point(section_index, vertex_index, on_top):
        z, width, crown = sections[section_index]
        fraction, height = ring[vertex_index]
        bottom = panel["depth"] if vertex_index >= profile_size else 0
        u, v, w, h = top if on_top else edge
        t = (z-sections[0][0])/(sections[-1][0]-sections[0][0])
        if on_top:
            uv = (u + .15 + (.5 + fraction*.5)*(w-.3), v + .15 + t*(h-.3))
        else:
            uv = (u + .15 + t*(w-.3), v + (h-.15 if bottom else .15))
        return [round(width*fraction, 4), round(crown+height-bottom, 4), z, *[round(c, 4) for c in uv]]

    faces = []
    for s in range(len(sections)-1):
        for i in range(len(ring)):
            j = (i+1) % len(ring)
            on_top = i < profile_size-1
            faces.append([point(s, i, on_top), point(s+1, i, on_top),
                          point(s+1, j, on_top), point(s, j, on_top)])
    for i, descending in ((0, False), (len(sections)-1, True)):
        # Cap the roll as a strip so the hollowed crown retains its built contour on the ends.
        cap = [point(i, k, False) for k in range(profile_size)]
        left, right = point(i, profile_size+1, False), point(i, profile_size, False)
        u, v, w, h = edge
        for k, (a, b) in enumerate(zip(cap, cap[1:])):
            pa = k/(profile_size-1)
            pb = (k+1)/(profile_size-1)
            floor_l = [left[0] + (right[0]-left[0])*pa, left[1], left[2]]
            floor_r = [left[0] + (right[0]-left[0])*pb, left[1], left[2]]
            xa, xb = u+.25 + (w-.5)*pa, u+.25+(w-.5)*pb
            quad = [a[:3]+[xa, v+.2], b[:3]+[xb, v+.2],
                    floor_r+[xb, v+h-.2], floor_l+[xa, v+h-.2]]
            faces.append(quad[::-1] if descending else quad)
    return faces


def editable_panel(name, faces):
    vertices, mesh_faces, known = {}, {}, {}
    for i, face in enumerate(faces):
        ids, uv = [], {}
        for x, y, z, u, v in face:
            position = (x, y, z)
            if position not in known:
                key = f"v{len(vertices):03x}"
                known[position] = key
                vertices[key] = position
            key = known[position]
            ids.append(key)
            uv[key] = [u, v]
        mesh_faces[f"f{i:03x}"] = {"vertices": ids, "uv": uv, "texture": 0}
    return {"name": name, "uuid": uid(name), "type": "mesh", "vertices": vertices,
            "faces": mesh_faces, "origin": [0, 0, 0], "rotation": [0, 0, 0], "color": 1}


def build_model():
    atlas = Image.new("RGBA", ATLAS_SIZE)
    x, y, row = 1, 1, 0
    cubes, elements = [], []
    packed_faces = {}
    for part in PARTS:
        size, center, rotation = part["size"], part["center"], part["rotation"]
        origin = [round(c-s/2, 4) for c, s in zip(center, size)]
        geo_faces, bb_faces = {}, {}
        for face in SIDES:
            w, h = face_size(part, face)
            tile = paint_face(part["material"], part["profile"], face, (w, h))
            key = (tile.size, tile.tobytes())
            if key not in packed_faces:
                if x + w + 1 >= atlas.width:
                    x, y, row = 1, y+row+2, 0
                if y + h + 1 >= 69:
                    raise ValueError(f"Saddle atlas overflow at {part['name']} / {face}")
                atlas.paste(tile, (x, y))
                packed_faces[key] = (x, y)
                x += w+2
                row = max(row, h)
            u, v = packed_faces[key]
            bb_faces[face] = {"uv": [u, v, u+w, v+h], "texture": 0}
            geo_faces[face] = ({"uv": [u+w, v+h], "uv_size": [-w, -h]} if face in ("up", "down")
                               else {"uv": [u, v], "uv_size": [w, h]})
        cubes.append({"origin": [-round(origin[0]+size[0], 4), *origin[1:]], "size": size,
                      "pivot": [-center[0], *center[1:]], "rotation": [-rotation[0], -rotation[1], rotation[2]],
                      "uv": geo_faces})
        elements.append({"name": part["name"], "uuid": uid(part["name"]), "type": "cube", "box_uv": False,
                         "from": origin, "to": [round(o+s, 4) for o, s in zip(origin, size)], "origin": center,
                         "rotation": rotation, "faces": bb_faces, "autouv": 0, "color": 1})
    panels = []
    for name, panel in PANELS.items():
        for region in ("top", "edge"):
            u, v, w, h = panel[region]
            atlas.paste(leather_panel(panel["material"], (w, h), edge=region == "edge"), (u, v))
        faces = panel_faces(panel)
        panels.append({"name": name, "faces": faces})
        elements.append(editable_panel(name, faces))
    return atlas, cubes, elements, panels


def girth_overlay():
    atlas = Image.new("RGBA", (256, 128))
    d = ImageDraw.Draw(atlas)
    edge, shadow, body, rim, wear, _ = PALETTE["strap"]
    def line(uv, color, points):
        u, v = uv
        d.line([(u+x, v+y) for x, y in points], fill=color)

    # Waist east/west share the same mirrored island. The edges taper into the suede backing.
    side = (42, 0)
    line(side, edge, [(8, 4), (8, 6), (7, 9), (6, 12)])
    line(side, body, [(9, 4), (9, 6), (8, 9), (7, 12)])
    line(side, shadow, [(10, 4), (10, 5), (9, 7), (9, 9), (8, 11), (8, 12)])
    line(side, rim, [(9, 6), (8, 7), (8, 8)])
    line(side, shadow, [(11, 4), (11, 12)])
    line(side, body, [(11, 6), (11, 7)])
    d.point((50, 9), fill=rim)
    d.point((49, 11), fill=wear)

    # Ventral UV is inverted end-to-end. Both of these bands meet the side runs.
    belly = (121, 0)
    line(belly, edge, [(0, 4), (11, 4)])
    line(belly, body, [(0, 3), (11, 3)])
    line(belly, rim, [(1, 3), (3, 3)])
    line(belly, rim, [(8, 3), (10, 3)])
    line(belly, shadow, [(0, 1), (11, 1)])
    return atlas


def uid(name):
    return str(uuid5(NAMESPACE_URL, "merlins-inferno/hyde-saddle/" + name))


def png_uri(image):
    out = BytesIO()
    image.save(out, format="PNG")
    return "data:image/png;base64," + base64.b64encode(out.getvalue()).decode("ascii")


def item_icon():
    palette = {".": (0, 0, 0, 0), "o": "#291c17", "d": "#423027", "b": "#634538",
               "h": "#805946", "l": "#a0795e", "m": "#757477", "p": "#a29e98"}
    pixels = (
        "................",
        ".........oo.....",
        "........obho....",
        "...oo..odhbbo...",
        "..obhoobhlbdo...",
        ".obhlbhhbbdoo...",
        ".odhbbbbbdoo....",
        "..oddoldddo.....",
        "....odbdodo.....",
        ".....obmopo.....",
        ".....odmbmo.....",
        ".....odmomo.....",
        ".....oo..oo.....",
        "................",
        "................",
        "................",
    )
    image = Image.new("RGBA", (16, 16))
    draw = ImageDraw.Draw(image)
    for y, row in enumerate(pixels):
        for x, pixel in enumerate(row):
            draw.point((x, y), fill=palette[pixel])
    return image


def save_authoring_files(atlas, cubes, elements, panels):
    description = {"identifier": "geometry.hyde_saddle", "texture_width": atlas.width,
                   "texture_height": atlas.height, "visible_bounds_width": 8, "visible_bounds_height": 5,
                   "visible_bounds_offset": [0, 1.5, 0]}
    bedrock = {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": description, "bones": [{"name": "body", "pivot": [0, 19, 1], "cubes": cubes}]}
    ]}
    runtime = ASSETS / "geo/hyde_saddle.geo.json"
    runtime.write_text(json.dumps(bedrock, indent=2) + "\n", encoding="utf-8")
    shell = {"texture_size": ATLAS_SIZE, "parts": panels}
    (ASSETS / "geometry").mkdir(parents=True, exist_ok=True)
    (ASSETS / "geometry/hyde_saddle_leather.json").write_text(json.dumps(shell, separators=(",", ":")) + "\n",
                                                             encoding="utf-8")
    bbmodel = {"meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
               "name": "Hyde Saddle", "model_identifier": "hyde_saddle",
               "resolution": {"width": atlas.width, "height": atlas.height}, "elements": elements,
               "outliner": [{"name": "body", "origin": [0, 19, 1], "rotation": [0, 0, 0],
                             "uuid": uid("body"), "export": True, "visibility": True,
                             "children": [e["uuid"] for e in elements]}],
               "textures": [{"name": "saddle.png", "id": "0", "uuid": uid("atlas"), "mode": "bitmap",
                             "internal": True, "saved": True, "width": atlas.width, "height": atlas.height,
                             "uv_width": atlas.width, "uv_height": atlas.height, "source": png_uri(atlas)}]}
    (SOURCE / "hyde_saddle.bbmodel").write_text(json.dumps(bbmodel, indent=2) + "\n", encoding="utf-8")


def generate():
    DEST.mkdir(parents=True, exist_ok=True)
    SOURCE.mkdir(parents=True, exist_ok=True)
    atlas, cubes, elements, panels = build_model()
    save_authoring_files(atlas, cubes, elements, panels)
    atlas.save(DEST / "saddle.png")
    girth_overlay().save(DEST / "saddle_girth.png")
    item_icon().save(ASSETS / "textures/item/hyde_saddle.png")


if __name__ == "__main__":
    generate()

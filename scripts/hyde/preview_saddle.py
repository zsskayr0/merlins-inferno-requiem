"""Render the current Hyde rig and saddle offline with Pillow and NumPy."""

import argparse
from functools import cache
from io import BytesIO
import json
from pathlib import Path
from zipfile import ZipFile

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from reference_renderer import matrix_rotation, transform

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/merlins_inferno"
OUTPUT = ROOT / "docs/hyde/model/12_saddle"
COATS = ASSETS / "textures/entity/hyde"
GEOMETRY = json.loads((ASSETS / "geo/hyde.geo.json").read_bytes())["minecraft:geometry"][0]
ANIMATIONS = json.loads((ASSETS / "animations/hyde.animation.json").read_bytes())["animations"]
PHENOTYPES = {"Basalt": "hyde", "Quartz": "quartz", "Carmite": "carmite"}
VIEWS = {"Três quartos": (123, 24), "Lateral": (90, 9), "Superior": (180, 90)}

# GeckoLib 4.8.4's VertexSet and per-face FaceUV order.
FACE_VERTICES = {
    "west": (6, 2, 1, 5), "east": (3, 7, 4, 0), "north": (2, 3, 0, 1),
    "south": (7, 6, 5, 4), "up": (6, 7, 3, 2), "down": (1, 0, 4, 5),
}
GIRTH_FACES = {"west", "east", "down"}
DEG = np.array([-1, -1, 1])
SHIFT = np.array([-1, 1, 1])
WALL = transform((0, 0, 0), (90, 0, 0), (0, 12.8, -10.4))
WHITE = np.array([-.35, .82, -.45])
FONT_DIR = Path("C:/Windows/Fonts")
TITLE = (226, 217, 201)
SUBTLE = (160, 165, 160)
BACKGROUND = (25, 30, 32)


def channel_at(channel, seconds):
    if isinstance(channel, list):
        return np.array(channel)
    keys = sorted((float(k), np.array(v)) for k, v in channel.items())
    times, values = zip(*keys)
    return np.array([np.interp(seconds, times, axis) for axis in np.array(values).T])


def pose_at(clip_name, phase):
    clip = ANIMATIONS["animation.hyde." + clip_name]
    seconds = phase * clip["animation_length"]
    return {
        bone: {channel: channel_at(track, seconds) for channel, track in tracks.items()}
        for bone, tracks in clip["bones"].items()
    }


def box_points(origin, size):
    x, y, z = origin
    w, h, l = size
    return np.array([
        (x, y, z, 1), (x+w, y, z, 1), (x+w, y+h, z, 1), (x, y+h, z, 1),
        (x, y, z+l, 1), (x+w, y, z+l, 1), (x+w, y+h, z+l, 1), (x, y+h, z+l, 1),
    ])


def uv_points(face):
    u, v = face["uv"]
    du, dv = face["uv_size"]
    corners = np.array([(u+du, v), (u, v), (u, v+dv), (u+du, v+dv)])
    return np.roll(corners, -face.get("uv_rotation", 0) // 90, axis=0)


def cube_faces(cube, matrix):
    origin = np.array(cube["origin"]) * SHIFT
    size = np.array(cube["size"])
    origin[0] -= size[0]
    inflate = cube.get("inflate", 0)
    local = transform(np.array(cube.get("pivot", [0, 0, 0])) * SHIFT,
                      np.array(cube.get("rotation", [0, 0, 0])) * DEG)
    points = (box_points(origin - inflate, size + 2 * inflate) @ (matrix @ local).T)[:, :3]
    return [(side, points[list(FACE_VERTICES[side])], uv_points(face)) for side, face in cube["uv"].items()]


def model_faces(coat, girth, pose, wall=False):
    matrices = {}
    faces = []
    for bone in GEOMETRY["bones"]:
        name = bone["name"]
        motion = pose.get(name, {})
        scale = motion.get("scale", [1, 1, 1])
        if name.startswith("patagium"):
            # HydeModel scales the membrane from the spread joint's actual rotation.
            parent_rotation = pose.get(bone["parent"], {}).get("rotation", (0, 0, 0))
            tension = min(1, abs(parent_rotation[2]) / 90) ** 2
            scale = (1, 1 + 19.44 * tension, 1 + .49 * tension)
        local = transform(
            np.array(bone["pivot"]) * SHIFT,
            (np.array(bone.get("rotation", [0, 0, 0])) + motion.get("rotation", [0, 0, 0])) * DEG,
            np.array(motion.get("position", [0, 0, 0])) * SHIFT,
            scale,
        )
        matrix = matrices.get(bone.get("parent"), WALL if wall else np.eye(4)) @ local
        matrices[name] = matrix
        for index, cube in enumerate(bone.get("cubes", [])):
            for side, verts, uv in cube_faces(cube, matrix):
                faces.append((verts, uv, coat, None))
                if girth is not None and name == "body" and index == 4 and side in GIRTH_FACES:
                    faces.append((verts, uv, girth, "girth"))
    return faces, matrices


@cache
def equipment_assets():
    model = json.loads((ASSETS / "geo/hyde_saddle.geo.json").read_bytes())["minecraft:geometry"][0]
    atlas = np.asarray(Image.open(COATS / "equipment/saddle.png").convert("RGBA"))
    return model["bones"][0]["cubes"], atlas


@cache
def leather_mesh():
    data = json.loads((ASSETS / "geometry/hyde_saddle_leather.json").read_bytes())
    return [(part["name"], np.asarray(face, dtype=float)) for part in data["parts"] for face in part["faces"]]


def equipment_faces(matrix):
    cubes, atlas = equipment_assets()
    faces = [(verts, uv, atlas, "saddle") for cube in cubes for _, verts, uv in cube_faces(cube, matrix)]
    for _, face in leather_mesh():
        world = (np.column_stack((face[:, :3], np.ones(4))) @ matrix.T)[:, :3]
        for ids in ([0, 1, 2], [2, 3, 0]):
            faces.append((world[ids], face[ids, 3:], atlas, "leather"))
    return faces


def fitted_model(coat, girth, pose, wall=False):
    faces, matrices = model_faces(coat, girth, pose, wall)
    faces.extend(equipment_faces(matrices["body"]))
    return faces, matrices


def render(faces, view, size, zoom=.90, debug=False, bounds=None):
    yaw, pitch = view
    width, height = size
    cam = matrix_rotation((pitch, 0, 0)) @ matrix_rotation((0, yaw, 0))
    projected = [verts @ cam.T for verts, _, _, _ in faces]
    if bounds is None:
        bounds = np.concatenate(projected)
    center = (bounds.min(0) + bounds.max(0)) / 2
    scale = zoom * min(np.array(size) / np.maximum(np.ptp(bounds, axis=0)[:2], 1))
    y, x = np.ogrid[-1:1:complex(height), -1:1:complex(width)]
    glow = np.clip(1 - .53 * x*x - .39 * y*y, 0, 1)[..., None]
    canvas = (np.array([20, 25, 28]) + glow * [30, 30, 28]).astype(np.uint8)
    depth_buffer = np.full((height, width), -np.inf)
    visible_surfaces = np.zeros((height, width), np.uint8)

    for (verts, uv, texture, overlay), projected_verts in zip(faces, projected):
        screen = (projected_verts - center) * [scale, -scale, 1] + [width/2, height/2, 0]
        a = screen[1] - screen[0]
        b = screen[-1] - screen[0]
        determinant = a[0]*b[1] - a[1]*b[0]
        if abs(determinant) < 1e-7:
            continue
        xa, ya = np.maximum(screen[:, :2].min(0).astype(int), 0)
        xb, yb = np.minimum(np.ceil(screen[:, :2].max(0)).astype(int) + 1, (width, height))
        if xb <= xa or yb <= ya:
            continue
        yy, xx = np.ogrid[ya:yb, xa:xb]
        xx = xx + .5 - screen[0, 0]
        yy = yy + .5 - screen[0, 1]
        s = (b[1]*xx - b[0]*yy) / determinant
        t = (a[0]*yy - a[1]*xx) / determinant
        z = screen[0, 2] + s*a[2] + t*b[2]
        target = np.s_[ya:yb, xa:xb]
        buffer = depth_buffer[target]
        depth_pass = z >= buffer - 1e-6 if overlay else z > buffer
        mask = (0 <= s) & (s < 1) & (0 <= t) & (t < 1) & depth_pass
        if len(screen) == 3:
            mask &= s + t <= 1
        if not mask.any():
            continue
        uvs = uv[0] + s[mask, None]*(uv[1]-uv[0]) + t[mask, None]*(uv[-1]-uv[0])
        pixel_u = np.clip(uvs[:, 0].astype(int), 0, texture.shape[1]-1)
        pixel_v = np.clip(uvs[:, 1].astype(int), 0, texture.shape[0]-1)
        pixels = texture[pixel_v, pixel_u]
        opaque = pixels[:, 3] >= 128
        mask[mask] = opaque
        normal = np.cross(verts[1] - verts[0], verts[-1] - verts[0])
        normal /= np.linalg.norm(normal)
        light = .70 + .30 * abs(normal @ WHITE)
        canvas[target][mask] = (pixels[opaque, :3] * light).clip(0, 255).astype(np.uint8)
        buffer[mask] = z[mask]
        visible_surfaces[target][mask] = 1 if overlay else 0
    image = Image.fromarray(canvas)
    return (image, visible_surfaces) if debug else image


def textures(coat):
    return np.asarray(Image.open(COATS / (coat + ".png")).convert("RGBA"))


def read_saddle():
    return np.asarray(Image.open(COATS / "equipment/saddle_girth.png").convert("RGBA"))


def print_text(board, position, text, size, color=TITLE, bold=False):
    family = "segoeuib.ttf" if bold else "segoeui.ttf"
    font_path = FONT_DIR / family
    font = ImageFont.truetype(str(font_path), size) if font_path.exists() else ImageFont.load_default(size)
    ImageDraw.Draw(board).text(position, text, font=font, fill=color)


def artboard(title, subtitle, size):
    board = Image.new("RGB", size, BACKGROUND)
    print_text(board, (32, 24), title, 35, bold=True)
    print_text(board, (33, 75), subtitle, 18, SUBTLE)
    return board


def phenotype_board(girth):
    panel = (439, 242)
    board = Image.new("RGB", (1365, 808), BACKGROUND)
    for column, label in enumerate(VIEWS):
        print_text(board, (16 + column*447, 13), label, 18, SUBTLE)
    for row, (phenotype, coat) in enumerate(PHENOTYPES.items()):
        faces, _ = fitted_model(textures(coat), girth, pose_at("idle", 0))
        for column, view in enumerate(VIEWS.values()):
            x, y = 16 + column*447, 43 + row*250
            board.paste(render(faces, view, panel), (x, y))
            if column == 0:
                print_text(board, (x+13, y+10), phenotype, 21, bold=True)
    board.save(OUTPUT / "hyde_saddle_views.png")


def saddle_closeup(girth):
    faces, _ = fitted_model(textures("hyde"), girth, {})
    view = (111, 32)
    camera = matrix_rotation((view[1], 0, 0)) @ matrix_rotation((0, view[0], 0))
    center = np.array([0, 21, 4]) @ camera.T
    bounds = np.array([center - [15, 10, 1], center + [15, 10, 1]])
    render(faces, view, (960, 620), zoom=1, bounds=bounds).save(OUTPUT / "hyde_saddle_closeup.png")


def saddle_fit(girth):
    board = Image.new("RGB", (1300, 476), BACKGROUND)
    for i, (title, coat, view, focus) in enumerate((
            ("Lateral · Quartz", "quartz", (91, 5), (0, 21, 4)),
            ("Superior · Carmite", "carmite", (180, 90), (0, 21, 3.5)))):
        x = 10 + i*647
        camera = matrix_rotation((view[1], 0, 0)) @ matrix_rotation((0, view[0], 0))
        center = np.array(focus) @ camera.T
        bounds = np.array([center - [14, 9, 1], center + [14, 9, 1]])
        faces, _ = fitted_model(textures(coat), girth, {})
        board.paste(render(faces, view, (633, 426), zoom=1, bounds=bounds), (x, 40))
        print_text(board, (x, 10), title, 20, bold=True)
    board.save(OUTPUT / "hyde_saddle_fit.png")


def player_skin(client_jar):
    path = "assets/minecraft/textures/entity/player/wide/steve.png"
    with ZipFile(client_jar) as jar:
        return np.asarray(Image.open(BytesIO(jar.read(path))).convert("RGBA"))


def player_box(texture, origin, size, pivot, rotation, tex_offset, world, inflation=0):
    w, h, l = size
    u, v = tex_offset
    u1, u2, u3, u4, u5 = u+l, u+l+w, u+l+2*w, u+2*l+w, u+2*l+2*w
    v1, v2 = v+l, v+l+h
    # The player's box UVs use the native HumanoidModel's Y-down coordinates.
    polygons = [
        ((5, 4, 0, 1), (u1, v, u2, v1)),
        ((2, 3, 7, 6), (u2, v1, u3, v)),
        ((0, 4, 7, 3), (u, v1, u1, v2)),
        ((1, 0, 3, 2), (u1, v1, u2, v2)),
        ((5, 1, 2, 6), (u2, v1, u4, v2)),
        ((4, 5, 6, 7), (u4, v1, u5, v2)),
    ]
    points = box_points(np.array(origin) - inflation, np.array(size) + 2*inflation)
    points = (points @ (world @ transform(pivot, rotation)).T)[:, :3]
    return [
        (points[list(ids)], np.array([(b, c), (a, c), (a, d), (b, d)]), texture, None)
        for ids, (a, c, b, d) in polygons
    ]


def rider_faces(texture, matrices, wall=False):
    anchor = matrices["saddle_anchor"] @ [0, 23.2, 2, 1]
    model = np.diag([-1., -1., 1., 1.])
    # Player.DEFAULT_VEHICLE_ATTACHMENT at 0.6 blocks and the standard 1.501-block model origin.
    model[:3, 3] = anchor[:3] + [0, (1.501 - .6)*16, 0]
    if wall:
        hips = anchor[:3] + [0, 0, 1.28]
        model[:3, 3] = hips + [0, 12.016, 0]
        model = transform(hips, (55, 0, 0)) @ model
    parts = [
        ((-4, -8, -4), (8, 8, 8), (0, 0, 0), (0, 0, 0), (0, 0), (32, 0), .5),
        ((-4, 0, -2), (8, 12, 4), (0, 0, 0), (0, 0, 0), (16, 16), (16, 32), .25),
        ((-8, 0, -2), (4, 12, 4), (-5, 2, 0), (-36, 0, .08), (40, 16), (40, 32), .25),
        ((4, 0, -2), (4, 12, 4), (5, 2, 0), (-36, 0, -.08), (32, 48), (48, 48), .25),
        ((-3.9, 12, -2), (4, 12, 4), (-1.9, 12, 0), (-81, 18, 4.5), (0, 16), (0, 32), .25),
        ((-.1, 12, -2), (4, 12, 4), (1.9, 12, 0), (-81, -18, -4.5), (16, 48), (0, 48), .25),
    ]
    faces = []
    for origin, size, pivot, rotation, base, outer, inflation in parts:
        faces.extend(player_box(texture, origin, size, pivot, rotation, base, model))
        faces.extend(player_box(texture, origin, size, pivot, rotation, outer, model, inflation))
    return faces


def rider_board(girth, skin):
    board = Image.new("RGB", (1540, 522), BACKGROUND)
    setups = [
        ("Quartz  ·  Montaria", "quartz", "walk", .36, (115, 17), True),
        ("Carmite  ·  Escalada", "carmite", "climb", .32, (73, 8), True),
        ("Basalt  ·  Planagem", "hyde", "glide", .30, (130, 34), True),
    ]
    for i, (label, coat, clip, phase, view, mounted) in enumerate(setups):
        x = (16, 564, 950)[i]
        size = ((538, 466), (376, 466), (574, 466))[i]
        wall = clip == "climb"
        faces, matrices = fitted_model(textures(coat), girth, pose_at(clip, phase), wall)
        if mounted:
            faces.extend(rider_faces(skin, matrices, wall))
        board.paste(render(faces, view, size), (x, 42))
        print_text(board, (x, 11), label, 21, bold=True)
    board.save(OUTPUT / "hyde_saddle_riding.png")


# Each panel advances through its own clip at a normalized phase to make the fitting comparable.
CLIPS = (
    ("Idle", "idle", .26, (125, 24)),
    ("Walk", "walk", .27, (95, 15)),
    ("Sprint", "sprint", .38, (116, 17)),
    ("Drift", "drift_left", .44, (126, 27)),
    ("Jump", "jump_run", .38, (104, 24)),
    ("Glide", "glide", .31, (128, 38)),
    ("Climb", "climb", .31, (98, 3)),
    ("Landing", "landing", .33, (119, 19)),
    ("Charge", "charge", .35, (121, 24)),
    ("Rest · Sentado", "sit", .44, (104, 19)),
    ("Rest · Deitado", "lie", .32, (118, 27)),
    ("Patágio", "deploy", .71, (115, 39)),
)


def panel_poses(clip, phase):
    if clip != "deploy" or phase <= .5:
        return pose_at(clip, phase*2 if clip == "deploy" else phase)
    # The controller folds the membrane as glide blends into fall.
    glide, fall = pose_at("glide", 0), pose_at("fall", 0)
    blend = (phase - .5)*2
    return {
        name: {channel: value*(1-blend) + fall.get(name, {}).get(channel, value)*blend
               for channel, value in tracks.items()}
        for name, tracks in glide.items()
    }


def clip_polygon(vertices, axis, bound, sign):
    """Clip a textured polygon against one plane, keeping UVs on the new vertices."""
    clipped = []
    for start, end in zip(vertices, np.roll(vertices, -1, axis=0)):
        start_inside = sign * (start[axis] - bound) >= 0
        end_inside = sign * (end[axis] - bound) >= 0
        if start_inside:
            clipped.append(start)
        if start_inside != end_inside:
            fraction = (bound - start[axis]) / (end[axis] - start[axis])
            clipped.append(start + fraction * (end - start))
    return np.array(clipped)


def verify_membrane_clearance():
    coat = textures("hyde")
    skin = np.maximum.reduce([textures(name)[..., 3] for name in PHENOTYPES.values()])
    membranes = [bone for bone in GEOMETRY["bones"] if bone["name"].startswith("patagium")]
    blocks, _ = equipment_assets()
    leather_floor = min(face[:, 1].min() for _, face in leather_mesh())
    for clip in ("deploy", "glide"):
        for phase in np.linspace(0, 1, 51):
            _, matrices = model_faces(coat, None, panel_poses(clip, phase))
            for bone in membranes:
                for _, verts, uv in cube_faces(bone["cubes"][0], matrices[bone["name"]]):
                    body_space = np.column_stack((verts, np.ones(len(verts)))) @ np.linalg.inv(matrices["body"]).T
                    if body_space[:, 1].max() >= leather_floor:
                        raise ValueError(f"Membrane reaches the sculpted leather at {clip} {phase:.2f}")
                    assert_clear(verts, uv, matrices["body"], blocks, skin, clip, phase)


def assert_clear(verts, uv, body, blocks, skin, clip, phase):
    for index, cube in enumerate(blocks):
        origin = np.array(cube["origin"]) * SHIFT
        size = np.array(cube["size"])
        origin[0] -= size[0]
        local = transform(np.array(cube["pivot"]) * SHIFT, np.array(cube["rotation"]) * DEG)
        corners = np.column_stack((verts, np.ones(len(verts)))) @ np.linalg.inv(body @ local).T
        polygon = np.column_stack((corners[:, :3], uv))
        for axis in range(3):
            polygon = clip_polygon(polygon, axis, origin[axis] + .015, 1)
            polygon = clip_polygon(polygon, axis, origin[axis] + size[axis] - .015, -1)
            if len(polygon) < 3:
                break
        else:
            points = polygon[:, 3:]
            samples = np.concatenate((points, (points + np.roll(points, 1, axis=0))*.5,
                                      points.mean(0, keepdims=True)))
            pixels = np.clip(samples.astype(int), 0, np.array(skin.shape[::-1])-1)
            if (skin[pixels[:, 1], pixels[:, 0]] >= 128).any():
                raise ValueError(f"Saddle cube {index} touches an opaque membrane at {clip} {phase:.2f}")


def motion_review(girth):
    panel = (345, 202)
    frames = 18
    basalts = [textures(name) for name in PHENOTYPES.values()]
    timeline = [
        artboard("Hyde  ·  Revisão de movimento", "Cada quadro percorre o seu próprio ciclo", (1450, 859))
        for _ in range(frames)
    ]
    for i, (label, clip, key_pose, view) in enumerate(CLIPS):
        x = 32 + (i % 4)*348
        y = 149 + (i // 4)*231
        coat = basalts[i % len(basalts)]
        wall = clip.startswith("climb")
        samples = [fitted_model(coat, girth, panel_poses(clip, phase), wall)[0]
                   for phase in [key_pose] + list(np.linspace(0, 1, frames, endpoint=False))]
        camera = matrix_rotation((view[1], 0, 0)) @ matrix_rotation((0, view[0], 0))
        bounds = np.concatenate([verts @ camera.T for sample in samples for verts, _, _, _ in sample])
        for canvas, faces in zip(timeline, samples[1:]):
            image, visible = render(faces, view, panel, bounds=bounds, debug=True)
            if not visible.any():
                raise ValueError(f"Saddle entirely occluded in {clip}")
            canvas.paste(image, (x, y))
            print_text(canvas, (x, y-26), label, 17, bold=True)
    timeline[0].save(OUTPUT / "hyde_saddle_motion.webp", save_all=True, append_images=timeline[1:],
                     duration=135, loop=0, quality=88, method=5)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--motion", action="store_true", help="also render the animated inspection loop")
    parser.add_argument("--client-jar", type=Path, default=Path.home() /
                        ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar",
                        help="local Minecraft JAR used only to read the default rider skin")
    args = parser.parse_args()
    girth = read_saddle()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    phenotype_board(girth)
    saddle_closeup(girth)
    saddle_fit(girth)
    rider_board(girth, player_skin(args.client_jar))
    if args.motion:
        verify_membrane_clearance()
        motion_review(girth)

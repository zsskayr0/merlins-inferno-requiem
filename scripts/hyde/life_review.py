"""Look at and measure Hyde clips without the game: contact sheets and foot, ground and pop checks."""
import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

import preview_saddle as view
from preview_saddle import channel_at, cube_faces, fitted_model, model_faces, print_text, render, textures
from reference_renderer import matrix_rotation

ANGLES = {'side': (90, 4), 'three': (123, 18), 'front': (172, 10), 'back': (40, 20), 'left': (-90, 4), 'top': (180, 88)}


def pose_of(clip, seconds):
    return {bone: {ch: channel_at(track, seconds) for ch, track in tracks.items()} for bone, tracks in clip['bones'].items()}


def floor():
    tile = np.full((8, 8, 4), (52, 62, 57, 255), np.uint8)
    tile[0] = tile[:, 0] = (78, 94, 85, 255)
    uv = np.array([[0, 0], [8, 0], [8, 8], [0, 8]], float)
    return [(np.array([[x, 0, z], [x + 8, 0, z], [x + 8, 0, z + 8], [x, 0, z + 8]], float), uv, tile, False)
            for x in range(-24, 24, 8) for z in range(-48, 48, 8)]


def sheet(library, rows, out, angles=('three', 'side'), columns=6, cell=(300, 215), saddle=False, start=0, end=1):
    """One row of evenly spaced frames for each clip and angle, over a floor that hides whatever sinks into it."""
    coat = textures('hyde')
    girth = view.read_saddle() if saddle else None
    width, height = cell
    board = Image.new('RGB', (width * columns, height * len(rows) * len(angles)))
    y = 0
    for name in rows:
        clip = library['animation.hyde.' + name]
        for angle in angles:
            v = ANGLES[angle]
            camera = matrix_rotation((v[1], 0, 0)) @ matrix_rotation((0, v[0], 0))
            center = np.array([0, 14, 1]) @ camera.T
            bounds = np.array([center - [44, 31.5, 1], center + [44, 31.5, 1]])
            for i in range(columns):
                t = (start + (end - start) * i / (columns - 1)) * clip['animation_length']
                pose = pose_of(clip, t)
                faces, _ = fitted_model(coat, girth, pose) if saddle else model_faces(coat, None, pose)
                image = render(list(faces) + floor(), v, cell, zoom=1, bounds=bounds)
                print_text(image, (6, 3), f'{name if i == 0 else ""} {t:.2f}s', 14)
                board.paste(image, (i * width, y))
            y += height
    board.save(out)


def solids():
    """Every bone with the corners of its solid cubes, parents first. Membranes are left out: they may drape."""
    bones = []
    for bone in view.GEOMETRY['bones']:
        cubes = [] if bone['name'].startswith('patagium') else [c for c in bone.get('cubes', []) if min(c['size']) > .3]
        points = [v for cube in cubes for _, v, _ in cube_faces(cube, np.eye(4))]
        corners = np.unique(np.round(np.concatenate(points), 6), axis=0) if points else np.zeros((0, 3))
        bones.append((bone['name'], bone.get('parent'), np.array(bone['pivot']) * view.SHIFT, np.c_[corners, np.ones(len(corners))]))
    return bones


SOLIDS = solids()


def extent(pose):
    """Lowest solid point of the trunk, the limbs and the head, and where each bone is."""
    low, rig = {}, {}
    for name, parent, pivot, corners in SOLIDS:
        motion = pose.get(name, {})
        local = view.transform(pivot, np.array(motion.get('rotation', [0, 0, 0])) * view.DEG,
                               np.array(motion.get('position', [0, 0, 0])) * view.SHIFT)
        matrix = rig[name] = rig.get(parent, np.eye(4)) @ local
        if len(corners):
            low[name] = float((corners @ matrix[1]).min())
    return low, rig


def measure(name, clip):
    """Worst sink below the floor, strongest limb pull out of its socket and fastest turn of any bone, in degrees a frame."""
    count = max(8, round(clip['animation_length'] * 20))
    sink, slip, fast = (0, ''), (0, ''), (0, '')
    last = None
    for i in range(count + 1):
        pose = pose_of(clip, i * clip['animation_length'] / count)
        low, _ = extent(pose)
        bone, y = min(low.items(), key=lambda kv: kv[1])
        sink = min(sink, (round(y, 2), f'{bone}@{i / count:.2f}'))
        for limb in ('front_L', 'front_R', 'hind_L', 'hind_R'):
            d = float(np.linalg.norm(pose[limb].get('position', [0])))
            slip = max(slip, (round(d, 2), f'{limb}@{i / count:.2f}'))
        if last:
            for b in pose:
                if 'rotation' in pose[b] and not b.startswith('ear'):
                    d = float(np.abs(pose[b]['rotation'] - last[b]['rotation']).max())
                    fast = max(fast, (round(d, 1), f'{b}@{i / count:.2f}'))
        last = pose
    return sink, slip, fast


if __name__ == '__main__':
    cli = argparse.ArgumentParser()
    cli.add_argument('library')
    cli.add_argument('--sheet')
    cli.add_argument('--angles', default='three,side')
    cli.add_argument('--columns', type=int, default=6)
    cli.add_argument('--saddle', action='store_true')
    cli.add_argument('clips', nargs='*')
    args = cli.parse_args()
    library = json.loads(Path(args.library).read_bytes())['animations']
    names = args.clips or [n[15:] for n in library]
    if args.sheet:
        sheet(library, names, args.sheet, args.angles.split(','), args.columns, saddle=args.saddle)
    else:
        for n in names:
            sink, slip, fast = measure(n, library['animation.hyde.' + n])
            print(f'{n:22} floor {sink[0]:6} {sink[1]:16} socket {slip[0]:5} {slip[1]:14} turn {fast[0]:5} {fast[1]}')

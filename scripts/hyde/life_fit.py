"""Do Hyde's living animations clear its own gear? Armour against the membrane and the saddle, and the head against a rider.

    python scripts/hyde/life_fit.py <library.json> [clips…]      # defaults to every clip that is not among the approved forty
"""
import json
import sys
from collections import defaultdict
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

from check_armor_fit import membrane_touches, shell_touches, triangles
from life_review import pose_of
from preview_armor import assets
from preview_saddle import GEOMETRY, cube_faces, equipment_faces, model_faces, rider_faces, textures

HEAD = ('neck', 'head', 'ear_L', 'ear_R', 'jaw')


def tris(quads):
    return np.array([np.asarray(q)[t] for q in quads for t in ([0, 1, 2], [2, 3, 0])])


def contacts(job):
    name, clip = job
    coat = textures('hyde')
    alpha = np.maximum.reduce([textures(n)[..., 3] for n in ('hyde', 'quartz', 'carmite')])
    saddle = np.array([v[t] for v, *_ in equipment_faces(np.eye(4)) for t in ([[0, 1, 2], [2, 3, 0]] if len(v) == 4 else [[0, 1, 2]])])
    sets = {m: assets(m)[2:] for m in ('demonblood', 'ebony')}
    skin = np.zeros((64, 64, 4), np.uint8)
    membranes = [b for b in GEOMETRY['bones'] if b['name'].startswith('patagium')]
    count = max(5, min(16, round(clip['animation_length'] * 6)))
    found = defaultdict(int)
    for i in range(count):
        _, bones = model_faces(coat, None, pose_of(clip, i * clip['animation_length'] / count))
        wings = [(v, uv) for b in membranes for _, v, uv in cube_faces(b['cubes'][0], bones[b['name']])]
        back = np.linalg.inv(bones['body'])
        for material, (parts, hardware) in sets.items():
            pieces = list(triangles(parts, bones))
            pieces += [(b['name'] + ' backing', tris([v for c in b['cubes'] for _, v, _ in cube_faces(c, bones[b['name']])])) for b in hardware if b.get("cubes")]
            for piece, t in pieces:
                if any(membrane_touches(t, v, uv, alpha) for v, uv in wings):
                    found[f'{material} {piece} x patagium'] += 1
                if shell_touches(t @ back[:3, :3].T + back[:3, 3], saddle):
                    found[f'{material} {piece} x saddle'] += 1
        rider = tris([f[0] for f in rider_faces(skin, bones)])
        for b in GEOMETRY['bones']:
            if b['name'] in HEAD and shell_touches(tris([v for c in b.get('cubes', []) for _, v, _ in cube_faces(c, bones[b['name']])]), rider):
                found[f'rider x {b["name"]}'] += 1
    return name, {k: f'{v}/{count}' for k, v in found.items()}


if __name__ == '__main__':
    library = json.loads(Path(sys.argv[1]).read_bytes())['animations']
    names = sys.argv[2:] or [n[15:] for n in list(library)]
    clean = 0
    with ProcessPoolExecutor() as pool:
        for name, found in pool.map(contacts, [(n, library['animation.hyde.' + n]) for n in names]):
            clean += not found
            for what, often in found.items():
                print(f'{name:20} {what:48} {often}')
    print(f'{clean} of {len(names)} clips without contacts')

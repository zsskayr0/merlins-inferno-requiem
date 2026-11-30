"""Bakes the Gloommire's trees into structure templates, four turns each (the paste feature does not rotate).

  python tools/evergarden/gloommire_trees.py <trees dir>

<trees dir> holds the sources: Sponge .schem files and/or pickles of (palette, grid[y, z, x]) for trees cut out of
world saves or split out of tree packs (in use: the great willow and Luna's mangroves). Any pale oak would be turned into mangrove (wood,
leaves, fences, slabs), creaking hearts into mangrove wood; pale hanging moss and resin go. Leaves are made persistent. Output: data/merlins_inferno/structure/gloommire_tree/<name>[_r1.._r3].nbt
"""
import os, sys, glob, pickle
import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grove_templates as G

OUT = os.path.join(os.path.dirname(G.OUT), 'gloommire_tree')
GONE = ('pale_hanging_moss', 'resin_clump', 'structure_void', 'barrier', 'sign', 'terracotta')
TURN = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'}
# shaped blocks the builders used for thin twigs and trims: each becomes a full block, wood or leaves, after what
# surrounds it
PARTIAL = ('fence', 'slab', 'stairs', 'trapdoor', '_wall', 'button', 'pressure_plate', 'door')
WOOD = 'minecraft:mangrove_wood[axis=y]'
LEAVES = 'minecraft:mangrove_leaves[distance=1,persistent=true,waterlogged=false]'


def restyle(state):
    name, _, props = state.partition('[')
    base = name.replace('minecraft:', '')
    if any(g in base for g in GONE):
        return None
    if base == 'creaking_heart':
        name = 'minecraft:mangrove_wood'
        props = 'axis=y]'
    if any(p in base for p in PARTIAL):
        return 'PARTIAL'
    d = dict(kv.split('=') for kv in props.rstrip(']').split(',')) if props else {}
    # every tree is mangrove: logs stay logs (ends showing), bark-all-round and stripped wood become mangrove wood,
    # and all leaves mangrove leaves
    if base.endswith('_log') or base.endswith('_stem'):
        name, d = 'minecraft:mangrove_log', {'axis': d.get('axis', 'y')}
    elif base.endswith('_wood') or base.endswith('_hyphae') or base.startswith('stripped_'):
        name, d = 'minecraft:mangrove_wood', {'axis': d.get('axis', 'y')}
    elif base.endswith('leaves'):
        name, d = 'minecraft:mangrove_leaves', {}
    if 'leaves' in name:
        d['persistent'] = 'true'
        d.pop('distance', None)
        d['distance'] = '1'
    if 'creaking_heart' in base:
        d = {'axis': 'y'}
    return name + ('[' + ','.join(f'{k}={v}' for k, v in sorted(d.items())) + ']' if d else '')


def turn_state(state):
    """The state a quarter turn clockwise (seen from above)."""
    name, _, props = state.partition('[')
    if not props:
        return state
    d = dict(kv.split('=') for kv in props.rstrip(']').split(','))
    if d.get('axis') in ('x', 'z'):
        d['axis'] = 'z' if d['axis'] == 'x' else 'x'
    if 'facing' in d and d['facing'] in TURN:
        d['facing'] = TURN[d['facing']]
    sides = {s: d[s] for s in TURN if s in d}
    for s, v in sides.items():
        d[TURN[s]] = v
    return name + '[' + ','.join(f'{k}={v}' for k, v in sorted(d.items())) + ']'


def settle_partials(g, pal, index):
    """Each fence, slab, stair or trapdoor becomes mangrove wood where it mostly touches wood, leaves where it mostly
    touches leaves (counting its 26 neighbours), and goes where it touches neither."""
    from scipy import ndimage
    part = index.pop('PARTIAL')
    for key in (WOOD, LEAVES):
        if key not in index:
            index[key] = len(pal)
            pal.append(key)
    woody = np.isin(g, [i for i, s in enumerate(pal) if 'mangrove_log' in s or 'mangrove_wood' in s])
    leafy = np.isin(g, [i for i, s in enumerate(pal) if 'leaves' in s])
    ring = np.ones((3, 3, 3))
    nw = ndimage.convolve(woody.astype(np.int32), ring, mode='constant')
    nl = ndimage.convolve(leafy.astype(np.int32), ring, mode='constant')
    at = g == part
    g = g.copy()
    g[at] = 0
    g[at & (nw > 0) & (nw >= nl)] = index[WOOD]
    g[at & (nl > nw)] = index[LEAVES]
    pal[part] = 'minecraft:air'
    return g


def weep(g, pal, seed):
    """Turns a round crown into a weeping one, the Gloommire's willow-mangroves: the dome of the crown is thinned, the
    leaves round the inner boughs are opened so the wood shows, and curtains of leaves hang from the underside and
    the rim of the crown, strands of varied length down toward the water. The trunk and the boughs stay as built."""
    from scipy import ndimage
    rng = np.random.default_rng(seed)
    leafy = np.isin(g, [i for i, s in enumerate(pal) if 'leaves' in s])
    woody = np.isin(g, [i for i, s in enumerate(pal) if 'mangrove_log' in s or 'mangrove_wood' in s])
    if not leafy.any():
        return g
    leaf = next(i for i, s in enumerate(pal) if 'leaves' in s)
    g = g.copy()
    H = g.shape[0]
    ys = np.nonzero(leafy.any(axis=(1, 2)))[0]
    top, low = ys.max(), ys.min()
    span = max(1, top - low)
    # the dome: the upper third of the crown loses leaves the higher it is, so the top reads flat and ragged
    for y in range(low + 2 * span // 3, top + 1):
        cut = 0.4 + 0.5 * (y - low - 2 * span / 3) / max(1, span / 3)
        drop = leafy[y] & (rng.random(leafy[y].shape) < cut)
        g[y][drop] = 0
    leafy = g == leaf
    # the boughs: leaves touching wood inside the crown's lower two thirds are opened, most of them
    near_wood = ndimage.binary_dilation(woody, structure=ndimage.generate_binary_structure(3, 1))
    band = np.zeros_like(leafy)
    band[low:low + 2 * span // 3 + 1] = True
    open_up = leafy & near_wood & band & (rng.random(g.shape) < 0.7)
    g[open_up] = 0
    leafy = g == leaf
    # the curtains: from the lowest leaf of a column, on the outer part of the crown, a strand hangs down
    occ = (g != 0).any(axis=0)
    zc, xc = [float(v.mean()) for v in np.nonzero(woody.any(axis=0))] if woody.any() else (g.shape[1] / 2, g.shape[2] / 2)
    radius = max(1.0, float(np.sqrt(((np.argwhere(leafy.any(axis=0)) - [zc, xc]) ** 2).sum(axis=1)).max()))
    ground = int(np.nonzero((g != 0).any(axis=(1, 2)))[0].min()) + 2

    def vine(**faces):
        state = 'minecraft:vine[' + ','.join(f'{k}={str(faces.get(k, False)).lower()}'
                                              for k in ('east', 'north', 'south', 'up', 'west')) + ']'
        if state not in pal:
            pal.append(state)
        return pal.index(state)

    tips = []
    strand = np.zeros(g.shape[1:], bool)
    for z, x in np.argwhere(leafy.any(axis=0)):
        r = np.hypot(z - zc, x - xc) / radius
        if r < 0.55 or rng.random() > 0.05 + 0.4 * (r - 0.55) / 0.45:
            continue
        # strands stand apart (none beside another), so they read as hanging threads, not walls of leaves
        if strand[max(0, z - 1):z + 2, max(0, x - 1):x + 2].any():
            continue
        col = np.nonzero(leafy[:, z, x])[0]
        start = int(col.min())
        reach = max(2, int((start - ground) * 0.55))
        length = min(reach, int(2 + rng.integers(0, 3) + 6 * r * rng.random()))
        strand[z, x] = True
        end = start
        for y in range(start - 1, max(ground, start - length) - 1, -1):
            if g[y, z, x] != 0:
                break
            g[y, z, x] = leaf
            end = y
        tips.append((end, z, x))
    # vines: a few strands end in a vine, and the boughs and trunk carry hanging tangles on their sides
    hang = vine(up=True)
    for y, z, x in tips:
        if y - 1 > ground and g[y - 1, z, x] == 0 and rng.random() < 0.3:
            g[y - 1, z, x] = hang
    sides = {(0, 1): 'west', (0, -1): 'east', (1, 0): 'north', (-1, 0): 'south'}  # (dz, dx) of the air: face toward wood
    wood_at = np.argwhere(woody)
    for y, z, x in wood_at:
        if y <= ground or rng.random() > 0.14:
            continue
        (dz, dx), face = list(sides.items())[rng.integers(0, 4)]
        zz, xx = z + dz, x + dx
        if not (0 <= zz < g.shape[1] and 0 <= xx < g.shape[2]) or g[y, zz, xx] != 0:
            continue
        v = vine(**{face: True})
        for k in range(int(rng.integers(1, 6))):
            yy = y - k
            if yy <= ground or g[yy, zz, xx] != 0:
                break
            g[yy, zz, xx] = v
    return g


def bake(name, palette, grid):
    pal = ['minecraft:air']
    index = {'minecraft:air': 0}
    remap = np.zeros(len(palette), np.int32)
    for i, s in enumerate(palette):
        r = restyle(s) if i and s != 'minecraft:air' else None
        if r is None:
            continue
        if r not in index:
            index[r] = len(pal)
            pal.append(r)
        remap[i] = index[r]
    g = remap[grid]
    if 'PARTIAL' in index:
        g = settle_partials(g, pal, index)
    if name.startswith('mangrove'):
        g = weep(g, pal, __import__('zlib').crc32(name.encode()))
    occ = np.nonzero(g)
    g = g[occ[0].min():occ[0].max() + 1, occ[1].min():occ[1].max() + 1, occ[2].min():occ[2].max() + 1]
    written = []
    for r in range(4):
        suffix = '' if r == 0 else f'_r{r}'
        G.save_structure(os.path.join(OUT, f'{name}{suffix}.nbt'), pal, g)
        written.append(f'{name}{suffix}')
        # a quarter turn clockwise seen from above: (z, x) -> (x, W-1-z)
        g = np.ascontiguousarray(np.rot90(g, k=-1, axes=(1, 2)))
        pal = [turn_state(s) for s in pal]
    return written


def main():
    src = sys.argv[1]
    names = []
    for f in sorted(glob.glob(os.path.join(src, '*.schem'))):
        pal, g = G.load_sponge(f)
        names += bake(os.path.splitext(os.path.basename(f))[0].lower(), pal, g)
    for f in sorted(glob.glob(os.path.join(src, '*.pkl'))):
        pal, g = pickle.load(open(f, 'rb'))
        names += bake(os.path.splitext(os.path.basename(f))[0].lower(), pal, g)
    print('\n'.join(names))


if __name__ == '__main__':
    main()

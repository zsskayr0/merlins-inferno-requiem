"""Builds the Emerald Grove's structure templates (data/merlins_inferno/structure/emerald_grove/).

  python tools/evergarden/grove_templates.py TREES_DIR CASTLES_DIR [PREVIEW_DIR]

TREES_DIR   the "individual schematics" folder of exsilit's tree repository (MCEdit .schematic files, t001 to t370)
CASTLES_DIR a folder holding the unpacked castle downloads (Neuschwanstein .schem, Zamok densik and Potmura .litematic)

Trees: every log (bark-all-round or not) becomes Rowanwood, the leaves Rowanwood leaves (persistent); the glass,
terracotta, wool and glowstone of the blossoms and lanterns go, their places filled with leaves, and the crowns are
closed and cleared of floating foliage (tidy_crown). A thin twig of fence goes too; planks become
Rowanwood Wood.

Ruins: fragments cut out of the castles, re-laid in one weathered masonry (stone bricks and cobblestone, mossy and
cracked), stripped of everything that is not stone (wood, glass, roofs of coloured tiles, furniture), then broken:
a collapse line across each fragment, holes, the loose pieces that no longer touch the ground taken away, rubble at
the foot of the walls, moss, vines and leaves. Each fragment is written at two levels of ruin.
"""
import gzip, io, os, struct, sys
import numpy as np

sys.setrecursionlimit(10000)
REPO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
OUT = os.path.join(REPO, "src", "main", "resources", "data", "merlins_inferno", "structure", "emerald_grove")
MOD = "merlins_inferno"
DATA_VERSION = 3955  # 1.21.1


# ======================================================================================================== NBT
class Tag:
    __slots__ = ("t", "v", "et")

    def __init__(self, t, v, et=None):
        self.t, self.v, self.et = t, v, et


def _read(d):
    p = [0]

    def u(fmt, n):
        val = struct.unpack_from(fmt, d, p[0])[0]
        p[0] += n
        return val

    def rd(t):
        if t == 1: return u('>b', 1)
        if t == 2: return u('>h', 2)
        if t == 3: return u('>i', 4)
        if t == 4: return u('>q', 8)
        if t == 5: return u('>f', 4)
        if t == 6: return u('>d', 8)
        if t == 7:
            n = u('>i', 4); val = np.frombuffer(d, np.int8, n, p[0]).copy(); p[0] += n; return val
        if t == 8:
            n = u('>H', 2); val = d[p[0]:p[0] + n].decode('utf-8', 'replace'); p[0] += n; return val
        if t == 9:
            et = d[p[0]]; p[0] += 1; n = u('>i', 4)
            return Tag(9, [rd(et) for _ in range(n)], et)
        if t == 10:
            r = {}
            while True:
                tt = d[p[0]]; p[0] += 1
                if tt == 0: break
                n = u('>H', 2); k = d[p[0]:p[0] + n].decode('utf-8', 'replace'); p[0] += n
                r[k] = Tag(tt, rd(tt))
            return r
        if t == 11:
            n = u('>i', 4); val = np.frombuffer(d, '>i4', n, p[0]).astype(np.int64); p[0] += 4 * n; return val
        if t == 12:
            n = u('>i', 4); val = np.frombuffer(d, '>i8', n, p[0]).copy(); p[0] += 8 * n; return val
        raise ValueError(t)

    p[0] = 3 + struct.unpack_from('>H', d, 1)[0]
    return rd(10)


def read_nbt(path):
    raw = open(path, 'rb').read()
    try:
        raw = gzip.decompress(raw)
    except OSError:
        pass
    return _read(raw)


def val(d, key, default=None):
    t = d.get(key)
    return default if t is None else t.v


def _write(out, tag):
    t, v = tag.t, tag.v
    if t == 1: out.write(struct.pack('>b', v))
    elif t == 3: out.write(struct.pack('>i', v))
    elif t == 8:
        b = v.encode('utf-8'); out.write(struct.pack('>H', len(b))); out.write(b)
    elif t == 9:
        out.write(struct.pack('>bi', tag.et, len(v)))
        for it in v:
            _write(out, it)
    elif t == 10:
        for k, it in v.items():
            kb = k.encode('utf-8')
            out.write(struct.pack('>bH', it.t, len(kb))); out.write(kb)
            _write(out, it)
        out.write(b'\x00')
    else:
        raise ValueError(t)


def save_structure(path, palette, grid):
    """grid [y, z, x] of palette indices; index 0 is air and is not written."""
    states = []
    for s in palette:
        name, _, props = s.partition('[')
        d = {"Name": Tag(8, name)}
        if props:
            d["Properties"] = Tag(10, {k: Tag(8, v) for k, v in (kv.split('=') for kv in props.rstrip(']').split(','))})
        states.append(Tag(10, d))
    ys, zs, xs = np.nonzero(grid)
    blocks = [Tag(10, {"pos": Tag(9, [Tag(3, int(x)), Tag(3, int(y)), Tag(3, int(z))], 3), "state": Tag(3, int(grid[y, z, x]))})
              for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist())]
    H, L, W = grid.shape
    root = {"DataVersion": Tag(3, DATA_VERSION), "size": Tag(9, [Tag(3, W), Tag(3, H), Tag(3, L)], 3),
            "palette": Tag(9, states, 10), "blocks": Tag(9, blocks, 10), "entities": Tag(9, [], 10)}
    out = io.BytesIO()
    out.write(b'\x0a\x00\x00')
    _write(out, Tag(10, root))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(gzip.compress(out.getvalue()))
    return len(blocks)


class Palette:
    def __init__(self):
        self.states = ['minecraft:air']
        self.index = {'minecraft:air': 0}

    def __call__(self, state):
        i = self.index.get(state)
        if i is None:
            i = self.index[state] = len(self.states)
            self.states.append(state)
        return i


def state(name, props=None):
    if not props:
        return name
    return name + '[' + ','.join('%s=%s' % (k, props[k]) for k in sorted(props)) + ']'


def parse_state(s):
    name, _, props = s.partition('[')
    d = {}
    if props:
        for kv in props.rstrip(']').split(','):
            k, v = kv.split('=')
            d[k] = v
    return name, d


# ====================================================================================================== trees
LOG_IDS = (17, 162)
LEAF_IDS = (18, 161)
BLOSSOM_IDS = {35, 159, 172, 95, 20, 160, 102, 171, 89}  # wool, clay, glass and glowstone woven through the crowns
GONE_IDS = {20, 95, 102, 160, 159, 172, 35, 171, 89, 85, 188, 189, 190, 191, 192, 113}  # glass, clay, wool, glowstone, fences
PLANK_IDS = {5, 125, 126}

# Only the three great blossom trees of the repository's first row: t367 stands at each grove's heart, and all three
# fill the rest of the grove.
TREES = {
    "heart": ["t367"],
    "tree": ["t365", "t366", "t367"],
}


def load_mcedit(path):
    r = read_nbt(path)
    W, H, L = val(r, 'Width'), val(r, 'Height'), val(r, 'Length')
    b = val(r, 'Blocks').astype(np.uint8).astype(np.int32).reshape(H, L, W)
    d = val(r, 'Data').astype(np.uint8).astype(np.int32).reshape(H, L, W)
    return b, d


def _neighbours(mask):
    """How many of the six face neighbours of each voxel are set."""
    m = np.pad(mask, 1).astype(np.int8)
    return (m[2:, 1:-1, 1:-1] + m[:-2, 1:-1, 1:-1] + m[1:-1, 2:, 1:-1] + m[1:-1, :-2, 1:-1]
            + m[1:-1, 1:-1, 2:] + m[1:-1, 1:-1, :-2])


def tidy_crown(g, leaves, blossom):
    """Rebuilds the crowns into solid, rounded foliage.

    The blossom trees came with their flowers mixed through the leaves, in wool, clay and glass. Those blocks are gone,
    but the places they took are crown: they become leaves (no colour comes back). Then the foliage is closed (grown
    by one block and shrunk back, in 3D), which fills the pits and the one-block seams between layers without moving the
    outline; every piece of foliage that does not touch the tree's wood is dropped (no leaf clouds floating free), and
    so are the stray leaves left hanging on one face."""
    from scipy import ndimage
    g[blossom & (g == 0)] = leaves
    ball = ndimage.generate_binary_structure(3, 1)
    leaf = g == leaves
    closed = ndimage.binary_closing(np.pad(leaf, 2), structure=ball, iterations=1)[2:-2, 2:-2, 2:-2]
    g[closed & (g == 0)] = leaves
    # dropping a stray can cut a piece loose, and the reverse: repeat both until nothing changes
    while True:
        solid = g != 0
        labels, _ = ndimage.label(solid, structure=np.ones((3, 3, 3)))
        loose = (g == leaves) & ~np.isin(labels, np.unique(labels[solid & (g != leaves)]))
        stray = (g == leaves) & (_neighbours(solid) <= 1)
        if not (loose.any() or stray.any()):
            break
        g[loose | stray] = 0


def lay_root_tips(g, wood_ids):
    """Lays down the root tips that climb into the air: a piece of wood low on the tree (in the first 14 layers, above
    the 3 at the ground) that joins neither the trunk nor a branch above is brought down to the ground layer, one block
    per column, so the root runs on along the soil instead of rising as a spike."""
    from scipy import ndimage
    wood = np.isin(g, list(wood_ids))
    foot = int(np.nonzero(wood.any(axis=(1, 2)))[0].min())
    top = min(g.shape[0], foot + 14)
    up = wood[foot:top].copy()
    up[:3] = False
    labels, n = ndimage.label(up, structure=np.ones((3, 3, 3)))
    for k in range(1, n + 1):
        piece = labels == k
        if piece[-1].any():
            continue  # reaches the top of the band: the trunk or a real branch
        ys, zs, xs = np.nonzero(piece)
        kind = g[foot + ys[0], zs[0], xs[0]]
        g[foot + ys, zs, xs] = 0
        for z, x in set(zip(zs.tolist(), xs.tolist())):
            if g[foot, z, x] == 0:
                g[foot, z, x] = kind


def convert_tree(path):
    b, d = load_mcedit(path)
    pal = Palette()
    log = {a: pal(state(f"{MOD}:rowanwood_log", {"axis": a})) for a in "xyz"}
    wood = pal(state(f"{MOD}:rowanwood_wood", {"axis": "y"}))
    leaves = pal(state(f"{MOD}:rowanwood_leaves", {"distance": "1", "persistent": "true", "waterlogged": "false"}))
    g = np.zeros(b.shape, np.int32)
    logs = np.isin(b, LOG_IDS)
    axis_bits = d & 12
    g[logs & (axis_bits == 0)] = log["y"]
    g[logs & (axis_bits == 4)] = log["x"]
    g[logs & (axis_bits == 8)] = log["z"]
    g[logs & (axis_bits == 12)] = wood
    g[np.isin(b, list(PLANK_IDS))] = wood
    g[np.isin(b, LEAF_IDS)] = leaves
    # vines keep their sides: data bits south=1, west=2, north=4, east=8
    for y, z, x in zip(*np.nonzero(b == 106)):
        bits = int(d[y, z, x])
        g[y, z, x] = pal(state("minecraft:vine", {"south": str(bool(bits & 1)).lower(), "west": str(bool(bits & 2)).lower(),
                                                 "north": str(bool(bits & 4)).lower(), "east": str(bool(bits & 8)).lower(),
                                                 "up": "false"}))
    # anything else (glass, wool, clay, glowstone, fences, stray blocks) is dropped
    tidy_crown(g, leaves, np.isin(b, list(BLOSSOM_IDS)))
    lay_root_tips(g, set(log.values()) | {wood})
    # trim to the tree's own box
    occupied = np.nonzero(g)
    y0, y1 = occupied[0].min(), occupied[0].max() + 1
    z0, z1 = occupied[1].min(), occupied[1].max() + 1
    x0, x1 = occupied[2].min(), occupied[2].max() + 1
    return pal, g[y0:y1, z0:z1, x0:x1]


# ====================================================================================================== castles
def varints(data):
    raw = data.astype(np.uint8).tobytes()
    out, i, n = [], 0, len(raw)
    while i < n:
        v = s = 0
        while True:
            byte = raw[i]; i += 1
            v |= (byte & 0x7F) << s
            if not byte & 0x80:
                break
            s += 7
        out.append(v)
    return np.array(out, np.int64)


def load_sponge(path):
    r = read_nbt(path)
    if 'Schematic' in r:
        r = val(r, 'Schematic')
    W, H, L = val(r, 'Width'), val(r, 'Height'), val(r, 'Length')
    if 'Blocks' in r:
        blk = val(r, 'Blocks'); pal = val(blk, 'Palette'); data = val(blk, 'Data')
    else:
        pal = val(r, 'Palette'); data = val(r, 'BlockData')
    inv = {t.v: k for k, t in pal.items()}
    return [inv[i] for i in range(len(inv))], varints(data).reshape(H, L, W)


def load_litematic(path):
    r = read_nbt(path)
    for _, reg in val(r, 'Regions').items():
        reg = reg.v
        size = val(reg, 'Size')
        W, H, L = abs(val(size, 'x')), abs(val(size, 'y')), abs(val(size, 'z'))
        pal = []
        for t in val(reg, 'BlockStatePalette').v:
            dd = t if isinstance(t, dict) else t.v
            props = {k: tt.v for k, tt in val(dd, 'Properties', {}).items()} if 'Properties' in dd else {}
            pal.append(state(val(dd, 'Name'), props))
        bits = max(2, (len(pal) - 1).bit_length())
        longs = [int(x) & 0xFFFFFFFFFFFFFFFF for x in val(reg, 'BlockStates').tolist()]
        total = W * H * L
        idx = np.empty(total, np.int64)
        mask = (1 << bits) - 1
        for i in range(total):
            start = i * bits
            li, off = start >> 6, start & 63
            v = longs[li] >> off
            if off + bits > 64:
                v |= longs[li + 1] << (64 - off)
            idx[i] = v & mask
        return pal, idx.reshape(H, L, W)


WOOD_WORDS = ('oak', 'spruce', 'birch', 'acacia', 'jungle', 'mangrove', 'bamboo', 'warped', 'crimson', 'cherry', 'planks',
              '_log', '_wood', 'stem', 'hyphae')
PLASTER = ('wool', 'concrete', 'mud', 'terracotta', 'pale_oak_planks')  # the castles' rendered walls: masonry here
DROP_WORDS = ('glass', 'pane', 'carpet', 'banner', '_bed', 'candle', 'torch', 'lantern', 'sign', 'button',
              'pressure_plate', 'lever', 'door', 'fence', 'bars', 'chain', '_rod', 'chest', 'barrel', 'furnace', 'smoker',
              'anvil', 'hopper', 'dispenser', 'note_block', 'lectern', 'bookshelf', 'shelf', 'cauldron', 'composter',
              'grindstone', 'cake', 'campfire', 'pot', 'sapling', 'scaffolding', 'ladder', 'cobweb', 'coral', 'skull',
              'spawner', 'dragon_egg', 'hay', 'tripwire', 'piston', 'lodestone', 'raw_', '_ore', 'mushroom', 'grass',
              'fern', 'bush', 'poppy', 'cornflower', 'orchid', 'flower', 'berry', 'water', 'sand', 'dirt', 'gravel', 'mud',
              'soul', 'clay', 'sea', 'dripstone', 'roots', 'copper', 'glazed', 'leaves', 'moss', 'podzol', 'vine',
              'bedrock', 'pumpkin', 'infested', 'trapdoor', 'dead_', 'path', 'tulip', 'allium', 'bluet', 'daisy', 'lily',
              'rose', 'dandelion', 'egg', 'iron_')
BRICKISH = ('brick', 'tile', 'polished', 'quartz', 'smooth', 'prismarine', 'chiseled', 'cut_',
            'pillar', 'basalt', 'purpur', 'sandstone')
RAW = ('stone', 'cobblestone', 'andesite', 'diorite', 'granite', 'tuff', 'deepslate', 'blackstone')


def classify(s):
    """'brick'/'raw' family and shape ('full'/'stairs'/'slab'/'wall') of a castle block, or None when it goes."""
    name, props = parse_state(s)
    b = name.split(':')[1]
    if b == 'air' or 'carpet' in b or 'glazed' in b:
        return None
    if any(w in b for w in PLASTER):
        return 'brick', 'full', {}
    if any(w in b for w in WOOD_WORDS) and 'sandstone' not in b:
        return None
    if any(w in b for w in DROP_WORDS) and not b.startswith('mossy_') and 'sandstone' not in b:
        return None
    shape = 'stairs' if b.endswith('_stairs') else 'slab' if b.endswith('_slab') else 'wall' if b.endswith('_wall') else 'full'
    if any(w in b for w in BRICKISH) or b.startswith('mossy_stone'):
        fam = 'chiseled' if 'chiseled' in b and shape == 'full' else 'brick'
    elif any(w in b for w in RAW):
        fam = 'raw'
    else:
        return None
    keep = {}
    if shape == 'stairs':
        keep = {k: props[k] for k in ('facing', 'half', 'shape') if k in props}
    elif shape == 'slab':
        keep = {'type': props.get('type', 'bottom')}
    elif shape == 'wall':
        keep = {k: props.get(k, 'none' if k != 'up' else 'true') for k in ('east', 'north', 'south', 'west', 'up')}
    return fam, shape, keep


def value_noise(shape, cell, rng):
    """Smooth noise in [0, 1] over a 2D or 3D grid, from a random lattice of the given cell size."""
    coarse = [max(2, s // cell + 2) for s in shape]
    lattice = rng.random(coarse)
    axes = [np.linspace(0, (s - 1) / cell, s) for s in shape]
    out = lattice
    for ax, a in enumerate(axes):
        i0 = np.floor(a).astype(int)
        t = a - i0
        t = t * t * (3 - 2 * t)
        sh = [1] * len(shape)
        sh[ax] = -1
        lo = np.take(out, i0, axis=ax)
        hi = np.take(out, np.minimum(i0 + 1, out.shape[ax] - 1), axis=ax)
        out = lo + (hi - lo) * t.reshape(sh)
    return out


def grounded(solid):
    """Solid voxels joined (6-way) to the ground: the foundation layers and the first course above them."""
    from scipy import ndimage
    lab, n = ndimage.label(solid)
    keep = np.unique(lab[:4][lab[:4] > 0])
    return np.isin(lab, keep)


FRAGMENTS = {
    # name: (castle, base y, x0, x1, z0, z1)
    "gatehouse": ("neus", 46, 0, 62, 288, 334),
    "bell_tower": ("neus", 46, 55, 104, 232, 285),
    "palace": ("neus", 46, 20, 95, 8, 62),
    "keep": ("zamok", 54, 50, 104, 34, 104),
    "north_wing": ("potmura", 33, 20, 82, 12, 55),
    "south_towers": ("potmura", 33, 20, 82, 48, 96),
}
LEVELS = {"worn": 0.45, "fallen": 0.8}


def make_ruin(src_pal, src, frag, level, seed):
    castle, _, x0, x1, z0, z1 = frag
    rng = np.random.default_rng(seed)
    cls = [classify(s) for s in src_pal]
    # the fragment's own base: the lowest layer where real masonry begins (not the rock it stands on)
    brick_mask = np.array([c is not None and c[0] != 'raw' for c in cls])
    column = src[:, z0:z1, x0:x1]
    per_layer = brick_mask[column].sum(axis=(1, 2))
    base = int(np.argmax(per_layer >= max(30, per_layer.max() * 0.12)))
    cut = column[max(0, base - 2):]
    keyed = np.array([c is not None for c in cls])
    solid = keyed[cut]
    # raw stone stays only where it is part of the masonry (within two blocks of it): the rock the castle was
    # built on, and the two foundation layers' rock, go
    from scipy import ndimage
    raw_mask = np.array([c is not None and c[0] == 'raw' for c in cls])
    raw = raw_mask[cut]
    masonry = solid & ~raw
    near = ndimage.binary_dilation(masonry, iterations=2)
    solid &= ~raw | near
    solid[:2] &= ~raw[:2]
    H, L, W = solid.shape
    if not solid.any():
        return None
    ys = np.arange(H).reshape(-1, 1, 1)
    top = np.where(solid.any(0), H - 1 - np.argmax(solid[::-1], axis=0), 0)
    # collapse: every column keeps a share of its height, lower on one side of the fragment, ragged
    n1 = value_noise((L, W), 14, rng)
    n2 = value_noise((L, W), 4, rng)
    angle = rng.random() * 2 * np.pi
    zz, xx = np.meshgrid(np.linspace(-1, 1, L), np.linspace(-1, 1, W), indexing='ij')
    tilt = (np.cos(angle) * xx + np.sin(angle) * zz) * 0.5 + 0.5
    keep_share = 1.0 - level * (0.45 + 0.4 * n1 + 0.35 * tilt) + 0.18 * (n2 - 0.5)
    keep_share = np.clip(keep_share, 0.04, 1.0)
    # nothing stands much taller than the grove's own trees
    keep_top = np.minimum(2 + (top - 2) * keep_share, 2 + 58 * (1 - 0.35 * level))
    solid &= ys <= keep_top[None]
    # holes, more of them higher up
    n3 = value_noise((H, L, W), 5, rng)
    holes = n3 > 0.82 - 0.25 * level * (ys / max(1, H - 1))
    solid &= ~(holes & (ys > 2))
    solid &= rng.random(solid.shape) > 0.04 * level * (ys > 2)
    solid = grounded(solid)
    removed_above = np.clip((top - keep_top), 0, None)

    pal = Palette()
    out = np.zeros((H, L, W), np.int32)
    moss_noise = value_noise((H, L, W), 6, rng)
    yfrac = ys / max(1, H - 1)
    for y, z, x in zip(*np.nonzero(solid)):
        fam, shape, props = cls[cut[y, z, x]]
        r = rng.random()
        mossy = moss_noise[y, z, x] * 0.9 + (1 - yfrac[y, 0, 0]) * 0.35 + level * 0.15 > 0.62
        if fam == 'chiseled':
            name = 'minecraft:chiseled_stone_bricks' if r > 0.3 else 'minecraft:cracked_stone_bricks'
        elif fam == 'brick':
            if shape == 'full':
                name = 'minecraft:mossy_stone_bricks' if mossy else 'minecraft:cracked_stone_bricks' if r < 0.22 + 0.15 * level else 'minecraft:stone_bricks'
            else:
                name = ('minecraft:mossy_stone_brick_' if mossy else 'minecraft:stone_brick_') + shape
        else:
            if shape == 'full':
                name = 'minecraft:mossy_cobblestone' if mossy else 'minecraft:cobblestone' if r < 0.7 else 'minecraft:andesite'
            else:
                name = ('minecraft:mossy_cobblestone_' if mossy else 'minecraft:cobblestone_') + shape
        p = dict(props)
        if shape in ('stairs', 'slab', 'wall'):
            p['waterlogged'] = 'false'
        out[y, z, x] = pal(state(name, p))

    # rubble at the foot of what fell: on the ground layer (index 2), around the columns that lost the most
    ground = 2
    fallen = np.zeros((L, W))
    from scipy import ndimage
    fallen = ndimage.uniform_filter(removed_above.astype(float), size=7)
    rubble_states = [pal(state('minecraft:cobblestone')), pal(state('minecraft:mossy_cobblestone')),
                     pal(state('minecraft:stone_brick_slab', {'type': 'bottom', 'waterlogged': 'false'})),
                     pal(state('minecraft:mossy_stone_brick_slab', {'type': 'bottom', 'waterlogged': 'false'})),
                     pal(state('minecraft:cracked_stone_bricks')), pal(state('minecraft:gravel'))]
    chance = np.clip(fallen / max(1.0, fallen.max()) * (0.35 + 0.35 * level), 0, 0.6)
    for z in range(L):
        for x in range(W):
            if out[ground, z, x] == 0 and rng.random() < chance[z, x]:
                out[ground, z, x] = rubble_states[rng.integers(len(rubble_states))]
                if rng.random() < 0.25 and out[ground + 1, z, x] == 0:
                    out[ground + 1, z, x] = rubble_states[rng.integers(4)]

    # greenery: moss on what faces the sky, vines down the walls, leaves draped over the broken tops
    filled = out != 0
    moss = pal(state('minecraft:moss_block'))
    carpet = pal(state('minecraft:moss_carpet'))
    leaves = [pal(state(f'{MOD}:rowanwood_leaves', {'distance': '1', 'persistent': 'true', 'waterlogged': 'false'})),
              pal(state('minecraft:azalea_leaves', {'distance': '1', 'persistent': 'true', 'waterlogged': 'false'})),
              pal(state('minecraft:flowering_azalea_leaves', {'distance': '1', 'persistent': 'true', 'waterlogged': 'false'}))]
    full_ids = {i for i, s in enumerate(pal.states) if not any(t in s for t in ('stairs', 'slab', 'wall', 'air'))}
    is_full = np.isin(out, list(full_ids)) & filled
    sky = np.ones((L, W), bool)
    for y in range(H - 1, -1, -1):
        exposed = is_full[y] & sky
        if y + 1 < H:
            exposed &= out[y + 1] == 0
        pick = exposed & (rng.random((L, W)) < 0.22 + 0.25 * level)
        out[y][pick] = moss
        top_free = exposed & (rng.random((L, W)) < 0.07) & (y + 1 < H)
        if y + 1 < H:
            # leaf clumps on broken wall tops
            for z, x in zip(*np.nonzero(top_free)):
                leaf = leaves[0] if rng.random() < 0.6 else leaves[1 + rng.integers(2)]
                for dy in range(1, 1 + rng.integers(1, 3)):
                    if y + dy < H and out[y + dy, z, x] == 0:
                        out[y + dy, z, x] = leaf
                for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                    zz2, xx2 = z + dz, x + dx
                    if 0 <= zz2 < L and 0 <= xx2 < W and out[y + 1, zz2, xx2] == 0 and rng.random() < 0.5:
                        out[y + 1, zz2, xx2] = leaf
        sky &= ~filled[y]
    # moss carpet over open ground inside and around the ruin
    for z in range(L):
        for x in range(W):
            if out[ground, z, x] == 0 and out[ground - 1, z, x] == 0 and rng.random() < 0.07:
                out[ground, z, x] = carpet
    # vines on outer faces
    walls = (out != 0) & is_full
    vine_cache = {}
    sides = (('north', 0, -1), ('south', 0, 1), ('west', -1, 0), ('east', 1, 0))  # side of the vine block that touches the wall
    for y in range(H - 1, ground, -1):
        for z in range(L):
            for x in range(W):
                if out[y, z, x] != 0:
                    continue
                touching = []
                for side, dx, dz in sides:
                    xx2, zz2 = x + dx, z + dz
                    if 0 <= xx2 < W and 0 <= zz2 < L and walls[y, zz2, xx2]:
                        touching.append(side)
                if touching and rng.random() < 0.012 + 0.012 * level:
                    props = {s: 'true' if s in touching[:1] else 'false' for s, _, _ in sides}
                    props['up'] = 'false'
                    vine = vine_cache.setdefault(touching[0], pal(state('minecraft:vine', props)))
                    length = rng.integers(2, 9)
                    for dy in range(length):
                        if y - dy <= ground or out[y - dy, z, x] != 0:
                            break
                        side = touching[0]
                        dx, dz = {s: (a, b) for s, a, b in sides}[side]
                        if not walls[y - dy, z + dz, x + dx]:
                            break
                        out[y - dy, z, x] = vine
    # trim empty margins (keep the two foundation layers)
    occ = np.nonzero(out)
    zlo, zhi = occ[1].min(), occ[1].max() + 1
    xlo, xhi = occ[2].min(), occ[2].max() + 1
    yhi = occ[0].max() + 1
    return pal, out[:yhi, zlo:zhi, xlo:xhi]


def castle_sources(root):
    import glob
    found = {}
    for p in glob.glob(os.path.join(root, '**', 'Neuschwanstein_small.schem'), recursive=True):
        found['neus'] = ('sponge', p)
    for p in glob.glob(os.path.join(root, '**', 'Zamok densik v4.litematic'), recursive=True):
        found['zamok'] = ('lite', p)
    for p in glob.glob(os.path.join(root, '**', 'PotmuraCastle*.litematic'), recursive=True):
        found['potmura'] = ('lite', p)
    return found


def main():
    trees_dir, castles_dir = sys.argv[1], sys.argv[2]
    preview = sys.argv[3] if len(sys.argv) > 3 else None
    report = []
    for group, names in TREES.items():
        for name in names:
            pal, g = convert_tree(os.path.join(trees_dir, name + '.schematic'))
            n = save_structure(os.path.join(OUT, group, f"{name}.nbt"), pal.states, g)
            report.append(f"tree {group}/{name}: {g.shape[2]}x{g.shape[0]}x{g.shape[1]}, {n} blocks")
            if preview:
                __import__("pickle").dump((pal.states, g), open(os.path.join(preview, f"{group}_{name}.pkl"), "wb"))
    sources = castle_sources(castles_dir)
    loaded = {}
    for frag_name, frag in FRAGMENTS.items():
        castle = frag[0]
        if castle not in loaded:
            kind, path = sources[castle]
            loaded[castle] = load_sponge(path) if kind == 'sponge' else load_litematic(path)
        src_pal, src = loaded[castle]
        for i, (level_name, level) in enumerate(LEVELS.items()):
            pal, g = make_ruin(src_pal, src, frag, level, seed=__import__("zlib").crc32((frag_name + level_name).encode()))
            n = save_structure(os.path.join(OUT, "ruins", f"{frag_name}_{level_name}.nbt"), pal.states, g)
            report.append(f"ruin {frag_name}_{level_name}: {g.shape[2]}x{g.shape[0]}x{g.shape[1]}, {n} blocks")
            if preview:
                import pickle
                pickle.dump((pal.states, g), open(os.path.join(preview, f"ruin_{frag_name}_{level_name}.pkl"), 'wb'))
    print("\n".join(report))


if __name__ == '__main__':
    main()

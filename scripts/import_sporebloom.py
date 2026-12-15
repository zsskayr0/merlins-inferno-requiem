"""Convert the supplied BO2 and MCEdit models into shared vanilla structure templates.

Usage: python scripts/import_sporebloom.py DOWNLOADS_DIRECTORY
Requires nbtlib, as does the Everspring importer. No runtime dependencies.
"""
import collections
import gzip
import hashlib
import io
import json
import re
import sys
import zipfile
from pathlib import Path

import nbtlib as nbt
from import_everspring_trees import DATA, ROOT, read_schem

NS = 'merlins_inferno:'
STEM = 'minecraft:mushroom_stem'
CAP = 'minecraft:red_mushroom_block'
GILL = 'minecraft:brown_mushroom_block'
FLECK = NS + 'mushroom_fleck'
PORE = NS + 'mushroom_pores'
BO2 = {'17': STEM, '159': CAP, '100': GILL, '82': FLECK, '19': PORE}
FAMILIES = {0: 'white', 1: 'orange', 4: 'yellow', 6: 'pink', 10: 'purple',
            11: 'blue', 12: 'brown', 13: 'green', 14: 'red'}
DIRECTIONS = ('down', 'up', 'north', 'south', 'west', 'east')


def size_of(coords):
    return [max(p[i] for p in coords) - min(p[i] for p in coords) + 1 for i in range(3)]


def write_template(name, blocks):
    low = [min(p[i] for p in blocks) for i in range(3)]
    palette = []
    entries = []
    for material in sorted(set(blocks.values())):
        state = nbt.Compound(Name=nbt.String(material))
        if material == GILL:
            state['Properties'] = nbt.Compound({d: nbt.String('false') for d in DIRECTIONS})
        palette.append(state)
        for p in sorted(p for p in blocks if blocks[p] == material):
            entries.append(nbt.Compound(pos=nbt.List[nbt.Int]([v-base for v, base in zip(p, low)]),
                                        state=nbt.Int(len(palette)-1)))
    doc = nbt.File({'DataVersion': nbt.Int(3955), 'size': nbt.List[nbt.Int](size_of(blocks)),
                    'palette': nbt.List[nbt.Compound](palette), 'blocks': nbt.List[nbt.Compound](entries),
                    'entities': nbt.List[nbt.Compound]([])})
    dest = DATA/'structure/sporebloom'/f'{name}.nbt'
    dest.parent.mkdir(parents=True, exist_ok=True)
    output = io.BytesIO()
    doc.write(output)
    dest.write_bytes(gzip.compress(output.getvalue(), mtime=0))
    return {'template': name, 'size': size_of(blocks), 'blocks': len(blocks)}


def reduce_model(raw, factor):
    # Preserve the topmost cap/spot in each cell, and the gills below it.
    cells = collections.defaultdict(list)
    for (x, y, z), role in raw.items():
        if y >= 0:
            cells[(x//factor, y//factor, z//factor)].append((y, role))
    blocks = {}
    for p, samples in cells.items():
        top = max(y for y, _ in samples)
        surface = collections.Counter(role for y, role in samples if y == top)
        ground_contact = p[1] == 0 and any(y == 0 and role == STEM for y, role in samples)
        blocks[p] = STEM if ground_contact else surface.most_common(1)[0][0]
    assert any(y == 0 and role == STEM for (_, y, _), role in blocks.items())
    return blocks


def read_bo2(raw):
    blocks, counts = {}, collections.Counter()
    for row in raw.decode('ascii').split('[DATA]')[1].strip().splitlines():
        coords, material = row.split(':')
        x, z, y = map(int, coords.split(','))
        blocks[x, y, z] = BO2[material.split('.')[0]]
        counts[material] += 1
    assert sum(counts.values()) == len(blocks)
    return blocks, counts


def round_clipped_rims(blocks):
    """Finish the planar cut faces of Lente 03 and 07 with a short, downturned lip.

    Keep the original voxels (including the flecks and eroded gills). Only extend
    the upper shell beyond the captured plane, following the height at each seam.
    """
    result = blocks.copy()
    columns = collections.defaultdict(dict)
    for (x, y, z), role in blocks.items():
        if role != STEM:
            columns[x, z][y] = role
    for axis in (0, 1):
        bounds = [p[axis] for p in columns]
        for edge, outward in [(min(bounds), -1), (max(bounds), 1)]:
            face = {p[1-axis]: col for p, col in columns.items() if p[axis] == edge}
            if len(face) < 9:
                continue
            low, high = min(face), max(face)
            radius = (high-low+1)/2
            middle = (low+high)/2
            for tangent, col in face.items():
                distance = (tangent-middle)/radius
                reach = round(radius*0.52*(1-distance**2))
                top = max(col)
                for step in range(1, reach+1):
                    normal = edge + outward*step
                    x, z = (normal, tangent) if axis == 0 else (tangent, normal)
                    y = top - round(step*0.35 + step**2/(2*max(reach, 1)))
                    skin = FLECK if col[top] == FLECK and step <= 2 else CAP
                    result[x, y, z] = skin
                    result[x, y-1, z] = GILL
    return result


def circular_cap(blocks):
    """Fit the single domed cap of model 07 to a voxel disk around its crown."""
    columns = collections.defaultdict(dict)
    result = {}
    for (x, y, z), role in blocks.items():
        if role == STEM:
            result[x, y, z] = role
        else:
            columns[x, z][y] = role
    xs, zs = zip(*columns)
    cx = round((min(xs) + max(xs)) / 2)
    cz = round((min(zs) + max(zs)) / 2)
    radius = round((max(zs) - min(zs)) / 2)
    for dx in range(-radius, radius + 1):
        for dz in range(-radius, radius + 1):
            if dx*dx + dz*dz > radius*radius:
                continue
            x, z = cx + dx, cz + dz
            source = (x, z)
            if source not in columns:
                source = min(columns, key=lambda p: (p[0]-x)**2 + (p[1]-z)**2)
            fall = round(((source[0]-x)**2 + (source[1]-z)**2)**0.5 / 2)
            for y, role in columns[source].items():
                result.setdefault((x, y-fall, z), role)
    return result


def import_lente(archive, entries, templates):
    geometries = {}
    for member in sorted(n for n in archive.namelist() if n.endswith('.bo2')):
        color, variant = map(int, re.fullmatch(r'ID(\d+) \(.+\)/(\d+)\.bo2', member).groups())
        blocks, counts = read_bo2(archive.read(member))
        signature = hashlib.sha256(repr(sorted(blocks.items())).encode()).hexdigest()
        assert geometries.setdefault(variant, signature) == signature
        entries.append(dict(source=member, size=size_of(blocks), blocks=len(blocks), materials=dict(counts),
                            family=FAMILIES.get(color), shape=variant))
        if color == 14:
            if variant == 7:
                blocks = circular_cap(blocks)
            elif variant == 3:
                blocks = round_clipped_rims(blocks)
            templates.append(write_template(f'giant_{variant:02}', blocks))
            for scale, divisor in [('garden', 4), ('small', 7)]:
                templates.append(write_template(f'{scale}_{variant:02}', reduce_model(blocks, divisor)))


def import_eremilion(archive, entries, templates):
    for member in sorted(n for n in archive.namelist() if n.endswith('.schematic')):
        doc = nbt.File.parse(io.BytesIO(gzip.decompress(archive.read(member))))
        w, h, length = [int(doc[k]) for k in ('Width', 'Height', 'Length')]
        pairs = list(zip(bytes(doc['Blocks']), bytes(doc['Data']), strict=True))
        assert len(pairs) == w*h*length and 'AddBlocks' not in doc
        count = collections.Counter(f'{block}.{meta}' for block, meta in pairs if block)
        name = Path(member).name
        selected = re.fullmatch(r'MUSH\.Red-Amanita\.n.(\d+)\.\d+blocks\.schematic', name)
        variant = int(selected[1]) if selected else 0
        entries.append(dict(source=name, size=[w, h, length], blocks=sum(count.values()),
                            materials=dict(count), selected=0 < variant <= 19))
        if 0 < variant <= 19:
            roles = {(100, 14): CAP, (100, 10): STEM, (159, 0): FLECK}
            # Bury the first block of the stem as in the author's planting instructions.
            blocks = {(i % w, i//(w*length)-1, (i//w) % length): roles[pair]
                      for i, pair in enumerate(pairs) if pair[0] and i >= w*length}
            templates.append(write_template(f'amanita_{variant:02}', blocks))


def main(source):
    catalog = {'sources': {}, 'lentebriesje': [], 'eremilion': [], 'templates': [], 'demos': []}
    for name, importer, key in [('Mushroom Repository by Lentebriesje.zip', import_lente, 'lentebriesje'),
                                ('aV1- REALISTIC MUSHROOMS - an EREMILIONS Bundle.zip', import_eremilion, 'eremilion')]:
        path = source/name
        catalog['sources'][name] = hashlib.sha256(path.read_bytes()).hexdigest()
        with zipfile.ZipFile(path) as archive:
            importer(archive, catalog[key], catalog['templates'])
    for name in ['jap-house-demo-1-19.schem', 'mushroom-demo-1-20.schem', 'thetrippymushroom.schem']:
        raw = (source/name).read_bytes()
        blocks = read_schem(raw)
        catalog['sources'][name] = hashlib.sha256(raw).hexdigest()
        catalog['demos'].append(dict(source=name, occupied_size=size_of(blocks), blocks=len(blocks),
                                     materials=dict(collections.Counter(b for b, _ in blocks.values()))))
    patch = source/'Mushroom Patch-By PixelNinja112.zip'
    catalog['sources'][patch.name] = hashlib.sha256(patch.read_bytes()).hexdigest()
    with zipfile.ZipFile(patch) as archive:
        catalog['patch_regions'] = [n for n in archive.namelist() if n.endswith('.mca')]
    dest = ROOT/'docs/evergarden/sporebloom_catalog.json'
    dest.write_text(json.dumps(catalog, indent=2, ensure_ascii=False)+'\n', encoding='utf-8')


if __name__ == '__main__':
    main(Path(sys.argv[1]))

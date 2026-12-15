"""Import supplied Luna/AndywaysMC trees without launching Minecraft.

Usage: python scripts/import_everspring_trees.py DOWNLOADS_DIRECTORY
Requires nbtlib. Input archives stay untouched; manifest records provenance and
leaf support. Only original logs/wood and leaves are retained. All decorative branches and other decorations are removed.
"""
from pathlib import Path
from collections import deque, Counter
import gzip
import hashlib
import io
import json
import sys
import zipfile
import nbtlib as nbt

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/merlins_inferno'


def state(text):
    name, _, props = text.partition('[')
    return name, dict(p.split('=') for p in props.rstrip(']').split(',')) if props else {}


def read_schem(raw):
    a = nbt.File.parse(io.BytesIO(gzip.decompress(raw)))
    a = a.get('Schematic', a)
    palette = {int(v): state(k) for k, v in a['Palette'].items()}
    w, h, length = (int(a[k]) for k in ('Width', 'Height', 'Length'))
    ids = []
    value = shift = 0
    for byte in bytes(a['BlockData']):
        value |= (byte & 127) << shift
        if byte & 128:
            shift += 7
        else:
            ids.append(value)
            value = shift = 0
    assert len(ids) == w*h*length
    return {(i % w, i // (w*length), (i // w) % length): palette[v]
            for i, v in enumerate(ids) if palette[v][0] != 'minecraft:air'}


def read_litematic(raw):
    a = nbt.File.parse(io.BytesIO(gzip.decompress(raw)))
    assert len(a['Regions']) == 1
    r = next(iter(a['Regions'].values()))
    w, h, length = (abs(int(r['Size'][k])) for k in ('x', 'y', 'z'))
    palette = [(str(p['Name']), {str(k): str(v) for k, v in p.get('Properties', {}).items()})
               for p in r['BlockStatePalette']]
    bits = max(2, (len(palette)-1).bit_length())
    words = [int(v) & ((1 << 64)-1) for v in r['BlockStates']]
    blocks = {}
    for i in range(w*h*length):
        bit = i*bits
        v = words[bit//64] >> (bit % 64)
        if bit % 64 + bits > 64:
            v |= words[bit//64+1] << (64-bit % 64)
        value = palette[v & ((1 << bits)-1)]
        if value[0] != 'minecraft:air':
            blocks[(i % w, i // (w*length), (i//w) % length)] = value
    return blocks


def neighbours(pos):
    for a in range(3):
        for d in (-1, 1):
            p = list(pos)
            p[a] += d
            yield tuple(p)


def save(blocks, family, name):
    converted = {}
    changes = Counter()
    for pos, (block, props) in blocks.items():
        props = dict(props)
        original = block
        if block.endswith('_leaves'):
            block = f'minecraft:{family}_leaves'
            props = {}
        elif block.endswith(('_log', '_wood')):
            # Retain only authored log/wood voxels; discard all decorative branches.
            block = f'minecraft:{family}_log'
            props = {'axis': props.get('axis', 'y')}
        else:
            changes[original+' -> removed'] += 1
            continue
        if block != original:
            changes[original+' -> '+block] += 1
        converted[pos] = (block, props)
    logs = {p for p, (b, _) in converted.items() if b.endswith(('_wood', '_log'))}
    leaves = {p for p, (b, _) in converted.items() if b.endswith('_leaves')}
    assert logs and leaves
    distance = {p: 0 for p in logs}
    queue = deque(logs)
    while queue:
        p = queue.popleft()
        if distance[p] == 6:
            continue
        for q in neighbours(p):
            if q in leaves and q not in distance:
                distance[q] = distance[p]+1
                queue.append(q)
    unsupported = leaves - distance.keys()
    for p in leaves:
        b, props = converted[p]
        props.update(distance=str(distance.get(p, 7)), persistent=str(p in unsupported).lower(), waterlogged='false')
    low = tuple(min(p[a] for p in converted) for a in range(3))
    size = tuple(max(p[a] for p in converted)-low[a]+1 for a in range(3))
    palette, lookup, entries = [], {}, []
    for p, (block, props) in sorted(converted.items()):
        key = block, tuple(sorted(props.items()))
        if key not in lookup:
            lookup[key] = len(palette)
            palette.append(nbt.Compound({'Name': nbt.String(block), 'Properties': nbt.Compound({k: nbt.String(v) for k, v in props.items()})}))
        entries.append(nbt.Compound({'pos': nbt.List[nbt.Int]([p[a]-low[a] for a in range(3)]), 'state': nbt.Int(lookup[key])}))
    dest = DATA / 'structure/everspring' / family / (name+'.nbt')
    dest.parent.mkdir(parents=True, exist_ok=True)
    nbt.File({'DataVersion': nbt.Int(3955), 'size': nbt.List[nbt.Int](size),
              'palette': nbt.List[nbt.Compound](palette), 'blocks': nbt.List[nbt.Compound](entries),
              'entities': nbt.List[nbt.Compound]([])}, gzipped=True).save(dest)
    saved = nbt.load(dest)
    assert {tuple(int(b['pos'][a])+low[a] for a in range(3)) for b in saved['blocks']} == set(converted)
    for entry in saved['blocks']:
        p = tuple(int(entry['pos'][a])+low[a] for a in range(3))
        s = saved['palette'][int(entry['state'])]
        assert (str(s['Name']), dict(s['Properties'])) == converted[p]
    root_y = min(p[1] for p in logs)
    return {'id': f'merlins_inferno:everspring/{family}/{name}', 'size': size, 'blocks': len(converted), 'removed_blocks': len(blocks)-len(converted),
            'root_y': root_y-low[1], 'persistent_leaves': len(unsupported), 'leaves': len(leaves),
            'material_changes': dict(changes)}


def main():
    source = Path(sys.argv[1])
    report = []
    hashes = {}
    for filename, family, selected in [
        ('Lunas_OakTrees.zip', 'oak', [f'OakTree_{i}.schem' for i in range(1, 10)]),
        ('Lunas_CherryTrees.zip', 'cherry', [f'CherryTree{i}.schem' for i in range(2, 11) if i != 8]+[f'Big_CherryTree{i}.schem' for i in range(1, 4)])]:
        hashes[filename] = hashlib.sha256((source/filename).read_bytes()).hexdigest()
        with zipfile.ZipFile(source/filename) as archive:
            for name in selected:
                member = next(p for p in archive.namelist() if p.endswith('/'+name))
                item = save(read_schem(archive.read(member)), family, 'luna_'+Path(name).stem.lower())
                item.update(archive=filename, member=member)
                report.append(item)
    filename = 'Oak Trees made by AndywaysMC.zip'
    hashes[filename] = hashlib.sha256((source/filename).read_bytes()).hexdigest()
    with zipfile.ZipFile(source/filename) as archive:
        member = next(p for p in archive.namelist() if p.endswith('.litematic'))
        blocks = read_litematic(archive.read(member))
        # Six separate authored trees in the two-row display, never split a crown.
        for i, (xmin, xmax, zmin, zmax) in enumerate([(37, 55, 0, 16), (56, 74, 0, 16),
                                                    (14, 28, 17, 25), (29, 44, 17, 25),
                                                    (0, 19, 0, 16), (19, 37, 0, 16)], 1):
            # Variants rejected in the user screenshots; keep stable IDs for the rest.
            if i in (2, 4, 5):
                continue
            tree = {p: s for p, s in blocks.items() if xmin <= p[0] < xmax and zmin <= p[2] < zmax}
            item = save(tree, 'oak', f'andyways_{i:02d}')
            item.update(archive=filename, member=member, source_bounds=[xmin, xmax, zmin, zmax])
            report.append(item)
    dest = ROOT/'docs/evergarden/everspring_import_manifest.json'
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps({'sources': hashes, 'trees': report}, indent=2)+'\n', encoding='utf-8')
    print(json.dumps([{k: t[k] for k in ('id', 'size', 'leaves', 'persistent_leaves')} for t in report], indent=2))


if __name__ == '__main__':
    main()

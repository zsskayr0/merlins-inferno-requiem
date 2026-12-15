"""Generate species assets, loot, and Sporebloom feature/pool data for Minecraft 1.21.1."""
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]/'src/main/resources'
NS = 'merlins_inferno'
DATA = ROOT/'data'/NS
ASSETS = ROOT/'assets'/NS
SPECIES = [
    ('redcap_bloom', 'red', '#bc3c38', 'Rubriflor'),
    ('ambercap', 'orange', '#d67632', 'Chapéu-de-âmbar'),
    ('sunspore', 'yellow', '#dfb442', 'Esporo-do-sol'),
    ('mosscap', 'green', '#67994a', 'Chapéu-de-musgo'),
    ('rosecap', 'pink', '#d782a3', 'Chapéu-de-rosa'),
    ('whitecap', 'white', '#e2d6b3', 'Chapéu-de-creme'),
    ('gentlebrown', 'brown', '#a37955', 'Pardo-manso'),
    ('falsebrown', 'brown', '#a37955', 'Falso-pardo'),
    ('violet_rotcap', 'purple', '#945ab0', 'Chapéu-pútrido violeta'),
    ('blueveil', 'blue', '#487fae', 'Véu-azul')
]
COLORS = {color: pigment for _, color, pigment, _ in SPECIES}
DIRECTIONS = ['north', 'east', 'south', 'west', 'up', 'down']


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')


def asset(folder, name, obj):
    write(ASSETS/folder/f'{name}.json', obj)


def data(folder, name, obj):
    write(DATA/folder/f'{name}.json', obj)


def texture(folder, name, image):
    dest = ASSETS/'textures'/folder/f'{name}.png'
    dest.parent.mkdir(parents=True, exist_ok=True)
    image.save(dest)


def shade(rgb, delta):
    return tuple(max(0, min(255, c+delta)) for c in rgb)


def pigment(hex_color):
    return tuple(bytes.fromhex(hex_color[1:]))


def surface(name, rgb):
    rng = random.Random(name)
    image = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), shade(rgb, rng.randrange(-8, 9)))
    d = ImageDraw.Draw(image)
    for _ in range(18):
        x, y = rng.randrange(16), rng.randrange(16)
        d.line((x, y, x+rng.randrange(1, 4), y), fill=shade(rgb, rng.randrange(-17, 16)))
    if name == 'mushroom_pores':
        for y in range(1, 16, 4):
            for x in range((y//4 % 2)*2, 16, 4):
                d.rectangle((x, y, x+1, y+1), fill=shade(rgb, -40))
    texture('block', name, image)


def drop(name, item=None, conditions=()):
    pool = {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{item or name}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}, *conditions]}
    data('loot_table/blocks', name, {'type': 'minecraft:block', 'pools': [pool]})


def cap_assets(name, hex_color, directional):
    model = f'{NS}:block/{name}'
    surface(name, pigment(hex_color))
    if directional:
        parts = []
        for i, face in enumerate(DIRECTIONS):
            rotation = {'y': i*90} if i < 4 else {'x': 270 if i == 4 else 90}
            for outside in (True, False):
                parts.append({'when': {face: str(outside).lower()},
                              'apply': {'model': model if outside else 'minecraft:block/mushroom_block_inside',
                                        **rotation, 'uvlock': outside}})
        asset('blockstates', name, {'multipart': parts})
        asset('models/block', name, {'parent': 'minecraft:block/template_single_face', 'textures': {'texture': model}})
    else:
        asset('blockstates', name, {'variants': {'': {'model': model}}})
        asset('models/block', name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}})
    asset('models/item', name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}})
    drop(name)


def sprite(species, rgb, seed):
    image = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(image)
    def draw_one(x, y, width, height):
        d.rectangle((x-1, y, x+1, y+height), fill='#ddc5a2')
        d.line((x-1, y+1, x-1, y+height), fill='#9d826d')
        pts = [(x-width, y), (x-width+1, y-2), (x-2, y-4), (x+1, y-4), (x+width-1, y-2), (x+width, y)]
        d.polygon(pts, fill=rgb)
        d.line((x-width, y, x+width, y), fill=shade(rgb, -34 if species == 'falsebrown' else -22))
        d.line((x-2, y-3, x, y-3), fill=shade(rgb, 25))
        d.point((x+2, y-1), fill=shade(rgb, 18))
        if species == 'falsebrown':
            d.line((x+1, y-2, x+2, y-2), fill=shade(rgb, -29))
            d.point((x-1, y-1), fill=shade(rgb, -20))
    if seed:
        draw_one(5, 10, 3, 4)
        draw_one(10, 8, 4, 6)
        d.line((4, 15, 11, 15), fill='#a68160')
    else:
        draw_one(8, 8, 6, 5)
        d.line((8, 14, 10, 13), fill='#bc9e80')
    return image


def cuboid(low, high, tex):
    return {'from': low, 'to': high, 'faces': {face: {'texture': '#'+tex} for face in DIRECTIONS}}


def plants(species, color, hex_color):
    rgb = pigment(hex_color)
    seed = species+'_sporeling'
    cluster = species+'_cluster'
    for name, is_seed in [(species, False), (seed, True)]:
        texture('item', name, sprite(species, rgb, is_seed))
        asset('models/item', name, {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}})
    asset('blockstates', seed, {'variants': {'': {'model': f'{NS}:block/{seed}'}}})
    asset('models/block', seed, {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                                 'textures': {'cross': f'{NS}:item/{seed}'}})
    drop(seed)
    # Cap and rim use separate pixels so the brown pair can also be identified on the host.
    skin = Image.new('RGB', (16, 16), rgb)
    ink = ImageDraw.Draw(skin)
    for x, y in [(2, 2), (9, 4), (4, 9), (11, 12)]:
        ink.line((x, y, x+2, y), fill=shade(rgb, 18))
    if species == 'falsebrown':
        for x, y in [(6, 4), (10, 8), (4, 12)]:
            ink.rectangle((x, y, x+1, y+1), fill=shade(rgb, -32))
    texture('block', cluster, skin)
    variants = {}
    for age in range(3):
        radius = 2+age
        model = f'{cluster}_{age}'
        tip = 2*radius + 1
        # North is the support. The short horizontal stem touches its south face at z=0.
        pieces = [cuboid([7, 8-age, 0], [9, 10-age, radius+1], 'stem'),
                  cuboid([8-radius, 9-age, 1], [8+radius, 10, tip], 'rim'),
                  cuboid([9-radius, 10, 1], [7+radius, 12, tip-1], 'cap')]
        asset('models/block', model, {'textures': {'stem': 'minecraft:block/mushroom_stem',
              'rim': f'{NS}:block/{cluster}' if species == 'falsebrown' else 'minecraft:block/mushroom_block_inside',
              'cap': f'{NS}:block/{cluster}', 'particle': f'{NS}:block/{cluster}'}, 'elements': pieces})
        for i, face in enumerate(DIRECTIONS[:4]):
            variants[f'age={age},facing={face}'] = {'model': f'{NS}:block/{model}', 'y': i*90}
    asset('blockstates', cluster, {'variants': variants})
    drop(cluster, species, [{'condition': 'minecraft:block_state_property', 'block': f'{NS}:{cluster}',
                             'properties': {'age': '2'}}])


def worldgen():
    base = f'{NS}:sporebloom/'
    small = [f'{base}{size}_{i:02}' for size in ['small', 'garden'] for i in range(1, 11)]
    red = [f'{base}amanita_{i:02}' for i in range(1, 20)]
    def feature(name, config):
        data('worldgen/configured_feature/evergarden', name, {'type': f'{NS}:sporebloom', 'config': config})
    feature('sporebloom_hosts', {'models': small, 'amanitas': red})
    for species, color, _, _ in SPECIES:
        config = {'models': small, 'species': species}
        if color == 'red':
            config['amanitas'] = red
        feature(species+'_sporeling', config)
    data('worldgen/placed_feature/evergarden', 'sporebloom_hosts', {
        'feature': f'{NS}:evergarden/sporebloom_hosts', 'placement': [
            {'type': 'minecraft:count', 'count': 9}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
            {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, {'type': 'minecraft:biome'}]})
    elements = []
    for color, weight in zip(COLORS, [5, 4, 4, 2, 2, 2, 5, 1, 1], strict=True):
        cap = ('minecraft' if color in ['red', 'brown'] else NS)+':'+color+'_mushroom_block'
        proc = 'minecraft:empty'
        if color != 'red':
            proc = base+color
            data('worldgen/processor_list/sporebloom', color, {'processors': [{'processor_type': 'minecraft:rule', 'rules': [
                {'input_predicate': {'predicate_type': 'minecraft:block_match', 'block': 'minecraft:red_mushroom_block'},
                 'location_predicate': {'predicate_type': 'minecraft:always_true'}, 'output_state': {'Name': cap}}]}]})
        for i in range(1, 11):
            elements.append({'weight': weight*(3 if i in [2, 6, 9, 10] else 1),
                             'element': {'element_type': 'minecraft:single_pool_element', 'location': f'{base}giant_{i:02}',
                                         'processors': proc, 'projection': 'rigid'}})
    name = 'sporebloom_canopies'
    data('worldgen/template_pool', name, {'name': f'{NS}:{name}', 'fallback': 'minecraft:empty', 'elements': elements})
    data('worldgen/structure', name, {'type': 'minecraft:jigsaw', 'biomes': [f'{NS}:sporebloom'],
         'step': 'surface_structures', 'spawn_overrides': {}, 'terrain_adaptation': 'none',
         'start_pool': f'{NS}:{name}', 'size': 1, 'start_height': {'absolute': -5},
         'project_start_to_heightmap': 'WORLD_SURFACE_WG', 'max_distance_from_center': 64,
         'use_expansion_hack': False})
    data('worldgen/structure_set', name, {'structures': [{'structure': f'{NS}:{name}', 'weight': 1}],
         'placement': {'type': 'minecraft:random_spread', 'salt': 61383027, 'spacing': 5, 'separation': 2}})


def main():
    for color, hex_color in COLORS.items():
        if color not in ['red', 'brown']:
            cap_assets(color+'_mushroom_block', hex_color, True)
    cap_assets('mushroom_fleck', '#e8cfab', False)
    cap_assets('mushroom_pores', '#cca369', False)
    for species, color, hex_color, _ in SPECIES:
        plants(species, color, hex_color)
    worldgen()


if __name__ == '__main__':
    main()
